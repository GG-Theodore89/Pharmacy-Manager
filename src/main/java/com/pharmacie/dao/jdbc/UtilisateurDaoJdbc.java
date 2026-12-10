package com.pharmacie.dao.jdbc;

import com.pharmacie.dao.UtilisateurDao;
import com.pharmacie.exception.EntiteIntrouvableException;
import com.pharmacie.exception.PharmacieException;
import com.pharmacie.model.Utilisateur;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class UtilisateurDaoJdbc implements UtilisateurDao {

    private static final String URL =
        System.getProperty("pharmacie.db.url", "jdbc:sqlite:pharmacie.db");

    private Connection connexion() throws SQLException {
        Connection connexion = DriverManager.getConnection(URL);
        try (Statement statement = connexion.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        } catch (SQLException e) {
            connexion.close();
            throw e;
        }
        return connexion;
    }

    @Override
    public void enregistrer(Utilisateur utilisateur) {
        String sql = "INSERT INTO utilisateur "
            + "(nom, prenom, adresse, email, mot_de_passe_hash, actif) "
            + "VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection connexion = connexion();
             PreparedStatement requete = connexion.prepareStatement(
                 sql, Statement.RETURN_GENERATED_KEYS)) {

            requete.setString(1, utilisateur.getNom());
            requete.setString(2, utilisateur.getPrenom());
            requete.setString(3, utilisateur.getAdresse());
            requete.setString(4, utilisateur.getEmail());
            requete.setString(5, utilisateur.getMotDePasseHash());
            requete.setInt(6, utilisateur.isActif() ? 1 : 0);

            requete.executeUpdate();

            try (ResultSet cles = requete.getGeneratedKeys()) {
                if (cles.next()) {
                    utilisateur.setId(cles.getInt(1));
                }
            }
        } catch (SQLException e) {
            throw new PharmacieException(
                "Impossible d'enregistrer l'utilisateur.", e);
        }
    }

    @Override
    public Utilisateur trouverParEmail(String email) {
        String sql = "SELECT id, nom, prenom, adresse, email, mot_de_passe_hash, actif "
            + "FROM utilisateur WHERE email = ?";

        try (Connection connexion = connexion();
             PreparedStatement requete = connexion.prepareStatement(sql)) {

            requete.setString(1, email);

            try (ResultSet resultat = requete.executeQuery()) {
                if (resultat.next()) {
                    return mapper(resultat);
                }
                return null;
            }
        } catch (SQLException e) {
            throw new PharmacieException(
                "Impossible de rechercher l'utilisateur par email.", e);
        }
    }

    @Override
    public void mettreAJour(Utilisateur utilisateur) {
        String sql = "UPDATE utilisateur SET nom = ?, prenom = ?, adresse = ?, "
            + "email = ?, mot_de_passe_hash = ?, actif = ? WHERE id = ?";

        try (Connection connexion = connexion();
             PreparedStatement requete = connexion.prepareStatement(sql)) {

            requete.setString(1, utilisateur.getNom());
            requete.setString(2, utilisateur.getPrenom());
            requete.setString(3, utilisateur.getAdresse());
            requete.setString(4, utilisateur.getEmail());
            requete.setString(5, utilisateur.getMotDePasseHash());
            requete.setInt(6, utilisateur.isActif() ? 1 : 0);
            requete.setInt(7, utilisateur.getId());

            if (requete.executeUpdate() == 0) {
                throw new EntiteIntrouvableException(
                    "Utilisateur introuvable : id=" + utilisateur.getId());
            }
        } catch (SQLException e) {
            throw new PharmacieException(
                "Impossible de mettre à jour l'utilisateur.", e);
        }
    }

    private Utilisateur mapper(ResultSet resultat) throws SQLException {
        return new Utilisateur(
            resultat.getInt("id"),
            resultat.getString("nom"),
            resultat.getString("prenom"),
            resultat.getString("adresse"),
            resultat.getString("email"),
            resultat.getString("mot_de_passe_hash"),
            resultat.getInt("actif") != 0
        );
    }
}
