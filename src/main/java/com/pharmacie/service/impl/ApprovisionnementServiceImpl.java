package com.pharmacie.service.impl;

import com.pharmacie.dao.ProduitDao;
import com.pharmacie.dto.ApproForm;
import com.pharmacie.dto.LigneApproForm;
import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.exception.EchecOperationException;
import com.pharmacie.exception.EntiteIntrouvableException;
import com.pharmacie.exception.RegleMetierException;
import com.pharmacie.model.Approvisionnement;
import com.pharmacie.model.Lot;
import com.pharmacie.model.Produit;
import com.pharmacie.service.ApprovisionnementService;
import com.pharmacie.transaction.ApprovisionnementUnitOfWork;
import com.pharmacie.transaction.ApprovisionnementUnitOfWorkFactory;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Coordonne l'enregistrement et la consultation des réceptions multi-lots. */
public class ApprovisionnementServiceImpl implements ApprovisionnementService {

    private final ApprovisionnementUnitOfWorkFactory unitOfWorkFactory;
    private final ProduitDao produitDao;

    public ApprovisionnementServiceImpl(
            ApprovisionnementUnitOfWorkFactory unitOfWorkFactory,
            ProduitDao produitDao) {
        this.unitOfWorkFactory = unitOfWorkFactory;
        this.produitDao = produitDao;
    }

    @Override
    public Approvisionnement enregistrer(ApproForm form, int userId) {
        // Toute validation de saisie et des produits se fait avant l'ouverture
        // de la transaction, afin de ne rien écrire si le formulaire est invalide.
        validerFormulaire(form, userId);
        verifierProduitsExistantsEtActifs(form);

        try (ApprovisionnementUnitOfWork unite = unitOfWorkFactory.commencer()) {
            try {
                // Le fournisseur est facultatif. Si son ID est présent, l'unité
                // délègue à FournisseurDao.trouverParId(id) sur la connexion partagée.
                Integer fournisseurId = form.getFournisseurId();
                if (fournisseurId != null && !unite.fournisseurExiste(fournisseurId)) {
                    throw new EntiteIntrouvableException(
                            "Le fournisseur d’identifiant " + fournisseurId + " n’existe pas."
                    );
                }

                // La date d'enregistrement est produite par le service ; la date
                // de réception vient du formulaire. L'en-tête est inséré en premier.
                Approvisionnement brouillon = new Approvisionnement(
                        0,
                        userId,
                        LocalDate.now(),
                        form.getDateReception(),
                        fournisseurId,
                        List.of()
                );

                Approvisionnement enregistre = unite.approvisionnementDao()
                        .enregistrer(brouillon);
                if (enregistre == null || enregistre.getId() <= 0) {
                    throw new EchecOperationException(
                            "L'enregistrement de l'approvisionnement n'a pas fourni d'identifiant valide."
                    );
                }

                // Chaque ligne devient un Lot rattaché à l'ID généré de l'en-tête.
                // Le DAO Lot doit laisser les quantités initiale et disponible
                // égales à la quantité reçue, conformément au constructeur du modèle.
                List<Lot> lots = creerLots(enregistre.getId(), form);
                for (Lot lot : lots) {
                    try {
                        unite.lotDao().enregistrer(lot);
                    } catch (IllegalArgumentException e) {
                        // Le DAO Lot rejette notamment un numéro déjà utilisé en base.
                        throw new DonneeInvalideException(e.getMessage());
                    }
                }

                // Une seule validation rend visibles l'en-tête et tous ses lots.
                unite.commit();

                return new Approvisionnement(
                        enregistre.getId(),
                        enregistre.getUtilisateurId(),
                        enregistre.getDateApprovisionnement(),
                        enregistre.getDateReception(),
                        enregistre.getFournisseurId(),
                        lots
                );
            } catch (RuntimeException e) {
                // Si une écriture échoue, l'en-tête et les lots sont annulés ensemble.
                try {
                    unite.rollback();
                } catch (RuntimeException rollbackErreur) {
                    e.addSuppressed(rollbackErreur);
                }
                throw e;
            }
        }
    }

    @Override
    public List<Approvisionnement> historique() {
        try (ApprovisionnementUnitOfWork unite = unitOfWorkFactory.commencer()) {
            try {
                List<Approvisionnement> resultat = new ArrayList<>();

                // Le DAO fournit les en-têtes ; les lots associés sont chargés
                // séparément puis remis dans l'objet Approvisionnement complet.
                for (Approvisionnement enTete : unite.approvisionnementDao().listerTous()) {
                    List<Lot> lots = unite.lotDao()
                            .trouverParApprovisionnement(enTete.getId());

                    resultat.add(new Approvisionnement(
                            enTete.getId(),
                            enTete.getUtilisateurId(),
                            enTete.getDateApprovisionnement(),
                            enTete.getDateReception(),
                            enTete.getFournisseurId(),
                            lots
                    ));
                }

                // Ordre stable : date la plus récente, puis ID décroissant.
                resultat.sort((a, b) -> {
                    int parDate = b.getDateApprovisionnement()
                            .compareTo(a.getDateApprovisionnement());
                    return parDate != 0 ? parDate : Integer.compare(b.getId(), a.getId());
                });

                unite.commit();
                return resultat;
            } catch (RuntimeException e) {
                try {
                    unite.rollback();
                } catch (RuntimeException rollbackErreur) {
                    e.addSuppressed(rollbackErreur);
                }
                throw e;
            }
        }
    }

    /** Valide les règles portant sur le formulaire et ses lignes. */
    private void validerFormulaire(ApproForm form, int userId) {
        if (userId <= 0) {
            throw new DonneeInvalideException(
                    "L’identifiant de l’utilisateur doit être positif."
            );
        }
        if (form == null) {
            throw new DonneeInvalideException(
                    "Le formulaire d’approvisionnement est obligatoire."
            );
        }
        if (form.getDateReception() == null) {
            throw new DonneeInvalideException("La date de réception est obligatoire.");
        }

        Integer fournisseurId = form.getFournisseurId();
        if (fournisseurId != null && fournisseurId <= 0) {
            throw new DonneeInvalideException(
                    "L’identifiant du fournisseur doit être positif."
            );
        }
        if (form.getLignes() == null || form.getLignes().isEmpty()) {
            throw new DonneeInvalideException(
                    "L’approvisionnement doit contenir au moins une ligne."
            );
        }

        // Un même numéro peut exister pour deux produits différents, mais pas
        // deux fois pour le même produit dans une réception.
        Map<Integer, Set<String>> numerosParProduit = new HashMap<>();
        for (LigneApproForm ligne : form.getLignes()) {
            if (ligne == null) {
                throw new DonneeInvalideException(
                        "Une ligne d’approvisionnement ne peut pas être vide."
                );
            }
            if (ligne.getProduitId() <= 0) {
                throw new DonneeInvalideException(
                        "L’identifiant du produit doit être positif."
                );
            }
            if (ligne.getNumeroLot() == null || ligne.getNumeroLot().trim().isEmpty()) {
                throw new DonneeInvalideException("Le numéro de lot est obligatoire.");
            }
            if (ligne.getQuantiteRecue() <= 0) {
                throw new DonneeInvalideException(
                        "La quantité reçue doit être strictement positive."
                );
            }
            if (ligne.getDatePeremption() == null
                    || ligne.getDatePeremption().isBefore(form.getDateReception())) {
                throw new DonneeInvalideException(
                        "La date de péremption doit être égale ou postérieure à la réception."
                );
            }

            Set<String> numerosDuProduit = numerosParProduit.computeIfAbsent(
                    ligne.getProduitId(), id -> new HashSet<>()
            );
            if (!numerosDuProduit.add(ligne.getNumeroLot().trim())) {
                throw new DonneeInvalideException(
                        "Un même numéro de lot apparaît plusieurs fois pour ce produit."
                );
            }
        }
    }

    /** Vérifie une seule fois chaque produit et applique RG-10. */
    private void verifierProduitsExistantsEtActifs(ApproForm form) {
        Set<Integer> produitsVerifies = new HashSet<>();
        for (LigneApproForm ligne : form.getLignes()) {
            int produitId = ligne.getProduitId();
            if (!produitsVerifies.add(produitId)) {
                continue;
            }

            Produit produit = produitDao.trouverParId(produitId);
            if (produit == null) {
                throw new EntiteIntrouvableException(
                        "Le produit d’identifiant " + produitId + " n’existe pas."
                );
            }
            if (!produit.isActif()) {
                throw new RegleMetierException(
                        "Le produit « " + produit.getNom()
                                + " » est inactif et ne peut pas être approvisionné."
                );
            }
        }
    }

    /** Crée un lot par ligne avec l'ID d'en-tête déjà généré. */
    private List<Lot> creerLots(int approvisionnementId, ApproForm form) {
        List<Lot> lots = new ArrayList<>();
        for (LigneApproForm ligne : form.getLignes()) {
            lots.add(new Lot(
                    approvisionnementId,
                    ligne.getProduitId(),
                    ligne.getNumeroLot().trim(),
                    ligne.getDatePeremption(),
                    ligne.getQuantiteRecue()
            ));
        }
        return lots;
    }
}
