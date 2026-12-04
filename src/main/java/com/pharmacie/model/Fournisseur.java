package com.pharmacie.model;

public class Fournisseur {

    private int id;
    private String nom;          
    private String telephone;    
    private String email;        
    private String adresse;      
    private boolean actif = true;

    public Fournisseur() {
    }

    public Fournisseur(String nom, String telephone, String email, String adresse) {
        this.nom = nom;
        this.telephone = telephone;
        this.email = email;
        this.adresse = adresse;
    }

    // Raccourci conservé : tes tests actuels continuent de compiler
    public Fournisseur(String nom, String telephone) {
        this(nom, telephone, null, null);
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getTelephone() { return telephone; }
    public void setTelephone(String telephone) { this.telephone = telephone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getAdresse() { return adresse; }
    public void setAdresse(String adresse) { this.adresse = adresse; }

    public boolean isActif() { return actif; }
    public void setActif(boolean actif) { this.actif = actif; }

    @Override
    public String toString() {
        return nom;
    }
}