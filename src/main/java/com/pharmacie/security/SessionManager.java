package com.pharmacie.security;

import com.pharmacie.model.Role;
import com.pharmacie.model.Utilisateur;

import java.util.Objects;

public class SessionManager {

    private Utilisateur utilisateurConnecte;

    public void ouvrirSession(Utilisateur utilisateur) {
        this.utilisateurConnecte = Objects.requireNonNull(
            utilisateur, "L'utilisateur connecté ne peut pas être null."
        );
    }

    public void fermerSession() {
        this.utilisateurConnecte = null;
    }

    public Utilisateur getUtilisateurConnecte() {
        return utilisateurConnecte;
    }

    public Role getRole() {
        return utilisateurConnecte == null ? null : utilisateurConnecte.getRole();
    }

    public boolean estAdmin() {
        return utilisateurConnecte != null && utilisateurConnecte.isAdmin();
    }

    public boolean doitChangerMotDePasse() {
        return utilisateurConnecte != null && utilisateurConnecte.isDoitChangerMotDePasse();
    }

    public boolean estConnecte() {
        return utilisateurConnecte != null;
    }
}
