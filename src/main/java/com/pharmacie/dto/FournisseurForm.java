package com.pharmacie.dto;

// Donnees saisies pour creer ou modifier un fournisseur (pas d'id : il est genere). 
public class FournisseurForm {

    private String nom;
    private String telephone;
    private String email;
    private String adresse;

    public FournisseurForm() {
    }

    public FournisseurForm(String nom, String telephone, String email, String adresse) {
        this.nom = nom;
        this.telephone = telephone;
        this.email = email;
        this.adresse = adresse;
    }

    // Raccourci pour les tests
    public FournisseurForm(String nom, String telephone) {
        this(nom, telephone, null, null);
    }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getTelephone() { return telephone; }
    public void setTelephone(String telephone) { this.telephone = telephone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getAdresse() { return adresse; }
    public void setAdresse(String adresse) { this.adresse = adresse; }
}