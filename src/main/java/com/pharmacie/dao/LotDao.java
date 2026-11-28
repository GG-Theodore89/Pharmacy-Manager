package com.pharmacie.dao;

import com.pharmacie.model.Lot;
import java.util.Optional;
import java.util.List;
import java.time.LocalDate;

public interface LotDao { /**
     * Enregistre un NOUVEAU lot (id == 0) et renseigne sur l'objet l'id genere.
     * L'approvisionnement du lot doit DEJA etre enregistre (lot.getApprovisionnementId() valide) :
     * le service sauvegarde l'approvisionnement puis tous ses lots dans UNE seule transaction.
     * Les controles RG-21 (quantite > 0), RG-22 (peremption >= date de reception de l'approvisionnement)
     * et RG-23 (numero de lot unique par produit, entre lignes du formulaire comprises) sont faits par
     * ApprovisionnementService AVANT l'appel ; la contrainte UNIQUE (produit, numero) sert de filet de securite.
     */
    void enregistrer(Lot lot);

    /** Le lot d'identifiant id, ou Optional.empty() s'il n'existe pas. */
    Optional<Lot> trouverParId(int id);

    /** TOUS les lots du produit (perimes et vides compris), tries par peremption croissante puis par id. */
    List<Lot> trouverParProduit(int produitId);

    /** Les lots d'une livraison (un approvisionnement), tries par id. Liste vide si aucun. */
    List<Lot> trouverParApprovisionnement(int approvisionnementId);

    /**
     * Lots VENDABLES du produit : quantite disponible > 0 et non perimes (RG-60 : peremption
     * >= aujourdhui), tries par peremption croissante puis par id (FEFO, RG-32).
     */
    List<Lot> trouverDisponiblesFefo(int produitId, LocalDate aujourdhui);

    /**
     * Retire qte du lot, de facon ATOMIQUE : le retrait n'a lieu que si la quantite disponible
     * est suffisante. Retourne false (et ne modifie rien) si le stock du lot est insuffisant,
     * si qte <= 0 ou si le lot n'existe pas.
     */
    boolean retirerQuantite(int lotId, int qte);

    /**
     * Remet qte dans le lot (annulation de vente, RG-41), de facon atomique. Retourne false (et ne
     * modifie rien) si le resultat depasserait la quantite initiale (RG-24), si qte <= 0
     * ou si le lot n'existe pas.
     */
    boolean ajouterQuantite(int lotId, int qte);

    /** Tous les lots avec quantite disponible > 0, perimes compris (alertes de peremption, RG-64). */
    List<Lot> listerAvecQuantitePositive();}
