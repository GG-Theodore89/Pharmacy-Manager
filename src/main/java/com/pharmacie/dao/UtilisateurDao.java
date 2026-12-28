package com.pharmacie.dao;

import com.pharmacie.model.Utilisateur;

import java.sql.Connection;
import java.util.List;

public interface UtilisateurDao {

    void enregistrer(Utilisateur utilisateur);

    Utilisateur trouverParId(int id);

    Utilisateur trouverParUsername(String username);

    Utilisateur trouverParEmail(String email);

    Utilisateur trouverAdmin();

    Utilisateur trouverAdmin(Connection connection);

    List<Utilisateur> listerTous();

    int compterAdmins();

    void mettreAJour(Utilisateur utilisateur);

    void mettreAJour(Utilisateur utilisateur, Connection connection);

    void supprimer(int id);
}
