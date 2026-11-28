package com.pharmacie.model;

import java.math.BigDecimal;

public class LignePanier {

    private int produit_id; // Identifiant du produit sélectionné
    private String nom; // Nom du produit affiché dans le panier
    private int quantite; // Quantité souhaitée
    private BigDecimal prixUnitaire; // Prix unitaire au moment de la préparation de la vente

    public LignePanier(int produit_id, String nom, int quantite, BigDecimal prixUnitaire) {
        this.produit_id = produit_id;
        this.nom = nom;
        this.quantite = quantite;
        this.prixUnitaire = prixUnitaire;
    }

    // Calcul du sous-total de la ligne
    public BigDecimal getSousTotal() {
        return prixUnitaire.multiply(BigDecimal.valueOf(quantite));
    }

    // Getters et Setters
    public int getProduitId() {
        return produit_id;
    }

    public String getNom() {
        return nom;
    }

    public int getQuantite() {
        return quantite;
    }

    public void setQuantite(int quantite) {
        this.quantite = quantite;
    }

    public BigDecimal getPrixUnitaire() {
        return prixUnitaire;
    }
}
