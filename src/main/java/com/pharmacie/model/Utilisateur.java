package com.pharmacie.model;

import java.util.List;
import java.util.Objects;

public class Utilisateur extends Personne {

    private String username;
    private String email;
    private String motDePasseHash;
    private Role role;
    private boolean doitChangerMotDePasse;
    private boolean actif;

    private List<Vente> ventes; // Could be removed and satisfy just with DB joins

    public Utilisateur(int id,
                       String username,
                       String nom,
                       String prenom,
                       String adresse,
                       String email,
                       String motDePasseHash,
                       Role role,
                       boolean doitChangerMotDePasse,
                       boolean actif) {
        super(id, nom == null ? "" : nom, prenom == null ? "" : prenom, adresse);
        this.username = username;
        this.email = email;
        this.motDePasseHash = motDePasseHash;
        this.role = Objects.requireNonNull(role, "Le rôle est obligatoire.");
        this.doitChangerMotDePasse = doitChangerMotDePasse;
        this.actif = actif;
    }

    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }

    public String getMotDePasseHash() {
        return motDePasseHash;
    }

    public Role getRole() {
        return role;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public boolean isDoitChangerMotDePasse() {
        return doitChangerMotDePasse;
    }

    public boolean isActif() {
        return actif;
    }

    public String getNomAffichage() {
        String prenom = getPrenom() == null ? "" : getPrenom().trim();
        String nom = getNom() == null ? "" : getNom().trim();
        String complet = (prenom + " " + nom).trim();
        return complet.isEmpty() ? username : complet;
    }
}
