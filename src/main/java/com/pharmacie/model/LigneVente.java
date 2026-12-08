package com.pharmacie.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class LigneVente {

    private int id;
    private int venteId;
    private int produitId; 

    // Informations historiques du produit
    private String nomProduit;

    private int quantite; //prix unitaire applique au moment de la vente , pour ne pas affectees les anciennes ventres par les modifs du prix 
    private BigDecimal prixUnitaire;
    private final List<VenteLot> venteLots = new ArrayList<>();

    private List<VenteLot> lotsPreleves = new ArrayList<>();
    // Constructeur vide utile notamment lors de la recuperation depuis la BDD
    public LigneVente() {
    }

    // Constructeur avec les informations principales
    public LigneVente(int venteId, int produitId,int quantite, BigDecimal prixUnitaire) {
        this.venteId = venteId;
        this.produitId = produitId;
        this.quantite = quantite;
        this.prixUnitaire = prixUnitaire;
    }
    //le sous total est calcule a partir de la quantite et du prix unitaire , pas necessaire de stocker comme attribut 
    
    // Calcul du sous-total
    public BigDecimal getSousTotal() {
        return prixUnitaire.multiply(BigDecimal.valueOf(quantite));
    }

    // Getters et Setters
    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getVenteId() {
        return venteId;
    }

    public void setVenteId(int venteId) {
        this.venteId = venteId;
    }

    public int getProduitId() {
        return produitId;
    }

    public void setProduitId(int produitId) {
        this.produitId = produitId;
    }

    public String getNomProduit() {
        return nomProduit;
    }

    public void setNomProduit(String nomProduit) {
        this.nomProduit = nomProduit;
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

    public void setPrixUnitaire(BigDecimal prixUnitaire) {
        this.prixUnitaire = prixUnitaire;
    }

    public List<VenteLot> getVenteLots() {
        return venteLots;
    }
    public List<VenteLot> getLotsPreleves() {
        return lotsPreleves;
    }   

    public void setLotsPreleves(List<VenteLot> lotsPreleves) {
        this.lotsPreleves = lotsPreleves;
    }
}