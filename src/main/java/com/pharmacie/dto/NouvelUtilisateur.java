package com.pharmacie.dto;

public class NouvelUtilisateur {
    private final String username;
    private final String nom;
    private final String prenom;
    private final String adresse;
    private final String email;
    private final String motDePasse;
    private final boolean actif;

    public NouvelUtilisateur(String username,
                             String nom,
                             String prenom,
                             String adresse,
                             String email,
                             String motDePasse,
                             boolean actif) {
        this.username = username;
        this.nom = nom;
        this.prenom = prenom;
        this.adresse = adresse;
        this.email = email;
        this.motDePasse = motDePasse;
        this.actif = actif;
    }

    public NouvelUtilisateur(String username,
                             String nom,
                             String prenom,
                             String adresse,
                             String email,
                             String motDePasse) {
        this(username, nom, prenom, adresse, email, motDePasse, true);
    }

    public NouvelUtilisateur(String username, String motDePasse) {
        this(username, "", "", null, null, motDePasse, true);
    }

    public String getUsername() {
        return username;
    }

    public String getNom() {
        return nom;
    }

    public String getPrenom() {
        return prenom;
    }

    public String getAdresse() {
        return adresse;
    }

    public String getEmail() {
        return email;
    }

    public String getMotDePasse() {
        return motDePasse;
    }

    public boolean isActif() {
        return actif;
    }
}
