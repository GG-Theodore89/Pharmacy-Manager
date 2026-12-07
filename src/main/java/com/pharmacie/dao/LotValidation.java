package com.pharmacie.dao;

import com.pharmacie.model.Lot;
import java.util.List;

/**
 * Contrôles de validité d'un NOUVEAU lot, partagés par LotDaoMemoire et
 * LotDaoJdbc.
 *
 * Pourquoi une classe à part ? Les deux implémentations du DAO doivent refuser
 * EXACTEMENT les mêmes
 * données, sinon un test qui réussit en mémoire pourrait échouer avec SQLite.
 * En écrivant les règles
 * une seule fois ici, elles ne peuvent pas diverger.
 *
 * Exceptions : uniquement celles de Java (IllegalArgumentException). Aucune
 * classe du package
 * com.pharmacie.exception n'est utilisée.
 *
 * Ce qui n'est PAS contrôlé ici :
 * - RG-22 (péremption >= date de réception) : la date de réception est sur
 * l'approvisionnement,
 * c'est ApprovisionnementService qui la contrôle ;
 * - rien d'autre : l'unicité du couple (produit, numéro de lot) est contrôlée
 * par
 * verifierNumeroUnique, à qui le DAO fournit la liste des lots déjà
 * enregistrés.
 */
public final class LotValidation {

    private LotValidation() {
    } // classe utilitaire : on ne crée jamais d'objet LotValidation

    /**
     * Rôle : refuser un lot qui ne peut pas être enregistré.
     * Appelée au début de enregistrer(), dans les deux DAO.
     */
    public static void verifierNouveauLot(Lot lot) {
        if (lot == null) {
            throw new IllegalArgumentException("Le lot est obligatoire.");
        }
        // Un lot qui a déjà un id est déjà dans la base : l'enregistrer encore créerait
        // un doublon.
        // (id == 0 signifie « pas encore enregistré », voir Lot)
        if (lot.getId() != 0) {
            throw new IllegalArgumentException("Ce lot est déjà enregistré (id " + lot.getId() + ").");
        }
        // Chaque lot appartient à UNE livraison et à UN produit.
        if (lot.getApprovisionnementId() <= 0) {
            throw new IllegalArgumentException("Le lot doit être rattaché à un approvisionnement.");
        }
        if (lot.getProduitId() <= 0) {
            throw new IllegalArgumentException("Le lot doit être rattaché à un produit.");
        }
        if (lot.getNumeroLot() == null || lot.getNumeroLot().isBlank()) {
            throw new IllegalArgumentException("Le numéro de lot est obligatoire.");
        }
        if (lot.getDatePeremption() == null) {
            throw new IllegalArgumentException("La date de péremption est obligatoire.");
        }
        // RG-21 : la quantité reçue (= quantité initiale) est strictement positive.
        if (lot.getQuantiteInitiale() <= 0) {
            throw new IllegalArgumentException("La quantité reçue doit être strictement positive.");
        }
        // RG-24 : la quantité disponible reste toujours entre 0 et la quantité
        // initiale.
        if (lot.getQuantiteDisponible() < 0
                || lot.getQuantiteDisponible() > lot.getQuantiteInitiale()) {
            throw new IllegalArgumentException(
                    "La quantité disponible doit être comprise entre 0 et la quantité initiale.");
        }
    }

    /**
     * Rôle : refuser un lot dont le numéro est déjà utilisé pour le même produit
     * (RG-23 : un numéro de lot
     * est unique par produit ; le même numéro reste accepté pour un AUTRE produit).
     * Elle vérifie ET lance l'exception elle-même : l'appelant n'écrit qu'un appel,
     * sans « if ».
     *
     * Le DAO lui fournit les lots déjà enregistrés : LotDaoMemoire passe sa liste,
     * LotDaoJdbc passe
     * trouverParProduit(...). La règle et le message sont ainsi écrits une seule
     * fois pour les deux DAO.
     *
     * @throws IllegalArgumentException si un lot existant a le même produit et le
     *                                  même numéro
     */
    public static void verifierNumeroUnique(Lot lot, List<Lot> lotsExistants) {
        for (Lot existant : lotsExistants) {
            if (existant.getProduitId() == lot.getProduitId()
                    && existant.getNumeroLot().equals(lot.getNumeroLot())) {
                throw new IllegalArgumentException("Le numéro de lot « " + lot.getNumeroLot()
                        + " » est déjà utilisé pour ce produit.");
            }
        }
    }
}