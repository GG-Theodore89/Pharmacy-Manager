package com.pharmacie.service.impl;

import com.pharmacie.dao.ApprovisionnementDao;
import com.pharmacie.dao.LotDao;
import com.pharmacie.dao.ProduitDao;
import com.pharmacie.dto.ApproForm;
import com.pharmacie.dto.LigneApproForm;
import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.exception.EntiteIntrouvableException;
import com.pharmacie.exception.RegleMetierException;
import com.pharmacie.model.Approvisionnement;
import com.pharmacie.model.Produit;
import com.pharmacie.service.ApprovisionnementService;
import com.pharmacie.model.Lot;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.ArrayList;

public class ApprovisionnementServiceImpl implements ApprovisionnementService {

    // Ces DAO seront utilisés pour les vérifications et la sauvegarde.
    private final ApprovisionnementDao approvisionnementDao;
    private final LotDao lotDao;
    private final ProduitDao produitDao;

    public ApprovisionnementServiceImpl(
            ApprovisionnementDao approvisionnementDao,
            LotDao lotDao,
            ProduitDao produitDao) {
        this.approvisionnementDao = approvisionnementDao;
        this.lotDao = lotDao;
        this.produitDao = produitDao;
    }

    @Override
    public Approvisionnement enregistrer(ApproForm form, int userId) {
        // Vérifie d'abord les données saisies dans le formulaire.
        validerFormulaire(form, userId);

        // Puis vérifie dans le DAO que les produits existent et sont actifs.
        verifierProduitsExistantsEtActifs(form);


        // La sauvegarde sera ajoutée après le raccordement aux DAO
        // et à la transaction.
        return null;
    }

    @Override
    public List<Approvisionnement> historique() {
        // Le chargement de l'historique sera ajouté avec les DAO.
        return List.of();
    }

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
            throw new DonneeInvalideException(
                    "La date de réception est obligatoire."
            );
        }

        // Le fournisseur est facultatif. S'il est fourni, son ID doit être positif.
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

        // Pour chaque produit, mémorise les numéros de lot déjà rencontrés
        // dans ce formulaire afin de détecter les doublons entre ses lignes.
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

            if (ligne.getNumeroLot() == null
                    || ligne.getNumeroLot().trim().isEmpty()) {
                throw new DonneeInvalideException(
                        "Le numéro de lot est obligatoire."
                );
            }

            if (ligne.getQuantiteRecue() <= 0) {
                throw new DonneeInvalideException(
                        "La quantité reçue doit être strictement positive."
                );
            }

            if (ligne.getDatePeremption() == null
                    || ligne.getDatePeremption().isBefore(form.getDateReception())) {
                throw new DonneeInvalideException(
                        "La date de péremption doit être égale ou postérieure à la date de réception."
                );
            }

            // Supprime les espaces au début et à la fin avant la comparaison.
            String numeroLotNormalise = ligne.getNumeroLot().trim();

            // Récupère les numéros déjà rencontrés pour ce produit.
            // Si c'est la première ligne de ce produit, crée un ensemble vide.
            Set<String> numerosDuProduit = numerosParProduit.computeIfAbsent(
                    ligne.getProduitId(),
                    id -> new HashSet<>()
            );

            // Set.add renvoie false si le numéro est déjà présent dans l'ensemble.
            // Cela signifie que le formulaire contient un doublon pour ce produit.
            if (!numerosDuProduit.add(numeroLotNormalise)) {
                throw new DonneeInvalideException(
                        "Un même numéro de lot apparaît plusieurs fois pour ce produit."
                );
            }
        }
    }

    /**
     * Vérifie chaque produit demandé dans le formulaire.
     * Un produit doit exister et être actif pour recevoir un approvisionnement.
     */
    private void verifierProduitsExistantsEtActifs(ApproForm form) {
        // Un produit peut apparaître dans plusieurs lignes si la livraison
        // contient plusieurs lots de ce produit. On évite alors de refaire
        // plusieurs fois la même recherche dans le DAO.
        Set<Integer> produitsDejaVerifies = new HashSet<>();

        for (LigneApproForm ligne : form.getLignes()) {
            int produitId = ligne.getProduitId();

            // Si cet ID a déjà été vérifié, on passe à la ligne suivante.
            if (!produitsDejaVerifies.add(produitId)) {
                continue;
            }

            // Recherche le produit dans les données via l'interface DAO.
            Produit produit = produitDao.trouverParId(produitId);

            // Dans ce code, on suppose que trouverParId renvoie null
            // lorsque le produit n'existe pas.
            if (produit == null) {
                throw new EntiteIntrouvableException(
                        "Le produit d’identifiant " + produitId + " n’existe pas."
                );
            }

            // RG-10 : un produit inactif ne peut pas recevoir
            // de nouvel approvisionnement.
            if (!produit.isActif()) {
                throw new RegleMetierException(
                        "Le produit « " + produit.getNom()
                                + " » est inactif et ne peut pas être approvisionné."
                );
            }
        }
    }

    /**
     * Prépare un objet Lot pour chaque ligne du formulaire.
     *
     * @param approvisionnementId identifiant de l'approvisionnement déjà créé
     * @param form formulaire contenant les lignes reçues
     * @return la liste des lots prêts à être enregistrés
     */
    private List<Lot> creerLots(int approvisionnementId, ApproForm form) {
        List<Lot> lots = new ArrayList<>();

        for (LigneApproForm ligne : form.getLignes()) {
            // Le numéro est nettoyé des espaces au début et à la fin.
            String numeroLot = ligne.getNumeroLot().trim();

            // Le constructeur de Lot associe le lot à l'approvisionnement.
            // Il initialise aussi quantité initiale et quantité disponible
            // avec la quantité reçue.
            Lot lot = new Lot(
                    approvisionnementId,
                    ligne.getProduitId(),
                    numeroLot,
                    ligne.getDatePeremption(),
                    ligne.getQuantiteRecue()
            );

            // Ajoute le lot préparé à la liste de cette réception.
            lots.add(lot);
        }

        return lots;
    }
}
