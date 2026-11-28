package com.pharmacie.service.impl;

import com.pharmacie.dao.ApprovisionnementDao;
import com.pharmacie.dao.LotDao;
import com.pharmacie.dao.ProduitDao;
import com.pharmacie.dto.ApproForm;
import com.pharmacie.dto.LigneApproForm;
import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.model.Approvisionnement;
import com.pharmacie.service.ApprovisionnementService;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ApprovisionnementServiceImpl implements ApprovisionnementService {

    // Ces DAO seront utilisés dans les étapes suivantes.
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
        validerFormulaire(form, userId);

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
            throw new DonneeInvalideException("L’identifiant de l’utilisateur doit être positif.");
        }

        if (form == null) {
            throw new DonneeInvalideException("Le formulaire d’approvisionnement est obligatoire.");
        }

        if (form.getDateReception() == null) {
            throw new DonneeInvalideException("La date de réception est obligatoire.");
        }

        Integer fournisseurId = form.getFournisseurId();
        if (fournisseurId != null && fournisseurId <= 0) {
            throw new DonneeInvalideException("L’identifiant du fournisseur doit être positif.");
        }

        if (form.getLignes() == null || form.getLignes().isEmpty()) {
            throw new DonneeInvalideException("L’approvisionnement doit contenir au moins une ligne.");
        }

        Map<Integer, Set<String>> numerosParProduit = new HashMap<>();

        for (LigneApproForm ligne : form.getLignes()) {
            if (ligne == null) {
                throw new DonneeInvalideException("Une ligne d’approvisionnement ne peut pas être vide.");
            }

            if (ligne.getProduitId() <= 0) {
                throw new DonneeInvalideException("L’identifiant du produit doit être positif.");
            }

            if (ligne.getNumeroLot() == null
                    || ligne.getNumeroLot().trim().isEmpty()) {
                throw new DonneeInvalideException("Le numéro de lot est obligatoire.");
            }

            if (ligne.getQuantiteRecue() <= 0) {
                throw new DonneeInvalideException("La quantité reçue doit être strictement positive.");
            }

            if (ligne.getDatePeremption() == null
                    || ligne.getDatePeremption().isBefore(form.getDateReception())) {
                throw new DonneeInvalideException(
                        "La date de péremption est obligatoire et doit être égale ou postérieure à la date de réception.");
            }

            String numeroLotNormalise = ligne.getNumeroLot().trim();

            // Récupère l'ensemble des numéros déjà rencontrés pour ce produit.
// Si le produit n'est pas encore dans la map, crée un ensemble vide
// et l'associe à son identifiant.
            Set<String> numerosDuProduit = numerosParProduit.computeIfAbsent(
                    ligne.getProduitId(),
                    id -> new HashSet<>()
            );

// Ajoute le numéro du lot à l'ensemble.
// Set.add() renvoie false si ce numéro était déjà présent
// pour ce produit : cela signale un doublon dans le formulaire.
            if (!numerosDuProduit.add(numeroLotNormalise)) {
                throw new DonneeInvalideException("Un même numéro de lot apparaît plusieurs fois pour ce produit.");
            }
        }
    }
}
