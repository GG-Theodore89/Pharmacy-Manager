package com.pharmacie.dao.jdbc;

import com.pharmacie.config.DatabaseConnection;
import com.pharmacie.dao.UtilisateurDao;
import com.pharmacie.exception.EntiteIntrouvableException;
import com.pharmacie.exception.PharmacieException;
import com.pharmacie.exception.RegleMetierException;
import com.pharmacie.model.Role;
import com.pharmacie.model.Utilisateur;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class UtilisateurDaoJdbc implements UtilisateurDao {

    private static final String COLONNES =
        "id, username, nom, prenom, adresse, email, mot_de_passe_hash, role, doit_changer_mdp, actif";

    private final DatabaseConnection databaseConnection;

    public UtilisateurDaoJdbc(DatabaseConnection databaseConnection) {
        this.databaseConnection = Objects.requireNonNull(
            databaseConnection, "Le fournisseur de connexion est obligatoire."
        );
    }

    private Connection connexion() throws SQLException {
        return databaseConnection.getConnection();
    }

    @Override
    public void enregistrer(Utilisateur utilisateur) {
        String sql = "INSERT INTO utilisateur "
            + "(username, nom, prenom, adresse, email, mot_de_passe_hash, role, doit_changer_mdp, actif) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection connexion = connexion();
             PreparedStatement requete = connexion.prepareStatement(
                 sql, Statement.RETURN_GENERATED_KEYS)) {

            requete.setString(1, utilisateur.getUsername());
            requete.setString(2, valeurOuVide(utilisateur.getNom()));
            requete.setString(3, valeurOuVide(utilisateur.getPrenom()));
            definirTexteOptionnel(requete, 4, utilisateur.getAdresse());
            definirTexteOptionnel(requete, 5, utilisateur.getEmail());
            requete.setString(6, utilisateur.getMotDePasseHash());
            requete.setString(7, utilisateur.getRole().name());
            requete.setInt(8, utilisateur.isDoitChangerMotDePasse() ? 1 : 0);
            requete.setInt(9, utilisateur.isActif() ? 1 : 0);

            requete.executeUpdate();

            try (ResultSet cles = requete.getGeneratedKeys()) {
                if (cles.next()) {
                    utilisateur.setId(cles.getInt(1));
                }
            }
        } catch (SQLException e) {
            throw traduireErreurSql("Impossible d'enregistrer l'utilisateur.", e);
        }
    }

    @Override
    public Utilisateur trouverParId(int id) {
        String sql = "SELECT " + COLONNES + " FROM utilisateur WHERE id = ?";

        try (Connection connexion = connexion();
             PreparedStatement requete = connexion.prepareStatement(sql)) {

            requete.setInt(1, id);

            try (ResultSet resultat = requete.executeQuery()) {
                return resultat.next() ? mapper(resultat) : null;
            }
        } catch (SQLException e) {
            throw new PharmacieException(
                "Impossible de rechercher l'utilisateur par identifiant.", e);
        }
    }

    @Override
    public Utilisateur trouverParUsername(String username) {
        if (username == null) {
            return null;
        }
        String sql = "SELECT " + COLONNES
            + " FROM utilisateur WHERE LOWER(TRIM(username)) = LOWER(TRIM(?))";

        try (Connection connexion = connexion();
             PreparedStatement requete = connexion.prepareStatement(sql)) {

            requete.setString(1, username);

            try (ResultSet resultat = requete.executeQuery()) {
                return resultat.next() ? mapper(resultat) : null;
            }
        } catch (SQLException e) {
            throw new PharmacieException(
                "Impossible de rechercher l'utilisateur par nom d'utilisateur.", e);
        }
    }

    @Override
    public Utilisateur trouverParEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        String sql = "SELECT " + COLONNES
            + " FROM utilisateur WHERE LOWER(TRIM(email)) = LOWER(TRIM(?))";

        try (Connection connexion = connexion();
             PreparedStatement requete = connexion.prepareStatement(sql)) {

            requete.setString(1, email);

            try (ResultSet resultat = requete.executeQuery()) {
                return resultat.next() ? mapper(resultat) : null;
            }
        } catch (SQLException e) {
            throw new PharmacieException(
                "Impossible de rechercher l'utilisateur par email.", e);
        }
    }

    @Override
    public Utilisateur trouverAdmin() {
        try (Connection connexion = connexion()) {
            return trouverAdmin(connexion);
        } catch (SQLException e) {
            throw new PharmacieException(
                "Impossible de rechercher le compte administrateur.", e);
        }
    }

    @Override
    public Utilisateur trouverAdmin(Connection connexion) {
        String sql = "SELECT " + COLONNES + " FROM utilisateur WHERE role = 'ADMIN'";

        try (Statement requete = connexion.createStatement();
             ResultSet resultat = requete.executeQuery(sql)) {

            if (!resultat.next()) {
                return null;
            }
            Utilisateur admin = mapper(resultat);
            if (resultat.next()) {
                throw new PharmacieException(
                    "État incohérent de la base : plusieurs comptes administrateurs détectés.");
            }
            return admin;
        } catch (SQLException e) {
            throw new PharmacieException(
                "Impossible de rechercher le compte administrateur.", e);
        }
    }

    @Override
    public List<Utilisateur> listerTous() {
        String sql = "SELECT " + COLONNES
            + " FROM utilisateur ORDER BY CASE WHEN role = 'ADMIN' THEN 0 ELSE 1 END, LOWER(username)";

        List<Utilisateur> utilisateurs = new ArrayList<>();
        try (Connection connexion = connexion();
             Statement requete = connexion.createStatement();
             ResultSet resultat = requete.executeQuery(sql)) {

            while (resultat.next()) {
                utilisateurs.add(mapper(resultat));
            }
            return utilisateurs;
        } catch (SQLException e) {
            throw new PharmacieException(
                "Impossible de lister les utilisateurs.", e);
        }
    }

    @Override
    public int compterAdmins() {
        String sql = "SELECT COUNT(*) FROM utilisateur WHERE role = 'ADMIN'";

        try (Connection connexion = connexion();
             Statement requete = connexion.createStatement();
             ResultSet resultat = requete.executeQuery(sql)) {

            return resultat.next() ? resultat.getInt(1) : 0;
        } catch (SQLException e) {
            throw new PharmacieException(
                "Impossible de compter les comptes administrateurs.", e);
        }
    }

    @Override
    public void mettreAJour(Utilisateur utilisateur) {
        try (Connection connexion = connexion()) {
            mettreAJour(utilisateur, connexion);
        } catch (SQLException e) {
            throw traduireErreurSql("Impossible de mettre à jour l'utilisateur.", e);
        }
    }

    @Override
    public void mettreAJour(Utilisateur utilisateur, Connection connexion) {
        String sql = "UPDATE utilisateur SET username = ?, nom = ?, prenom = ?, adresse = ?, "
            + "email = ?, mot_de_passe_hash = ?, role = ?, doit_changer_mdp = ?, actif = ? "
            + "WHERE id = ?";

        try (PreparedStatement requete = connexion.prepareStatement(sql)) {

            requete.setString(1, utilisateur.getUsername());
            requete.setString(2, valeurOuVide(utilisateur.getNom()));
            requete.setString(3, valeurOuVide(utilisateur.getPrenom()));
            definirTexteOptionnel(requete, 4, utilisateur.getAdresse());
            definirTexteOptionnel(requete, 5, utilisateur.getEmail());
            requete.setString(6, utilisateur.getMotDePasseHash());
            requete.setString(7, utilisateur.getRole().name());
            requete.setInt(8, utilisateur.isDoitChangerMotDePasse() ? 1 : 0);
            requete.setInt(9, utilisateur.isActif() ? 1 : 0);
            requete.setInt(10, utilisateur.getId());

            if (requete.executeUpdate() == 0) {
                throw new EntiteIntrouvableException(
                    "Utilisateur introuvable : id=" + utilisateur.getId());
            }
        } catch (SQLException e) {
            throw traduireErreurSql("Impossible de mettre à jour l'utilisateur.", e);
        }
    }

    @Override
    public void supprimer(int id) {
        String sql = "DELETE FROM utilisateur WHERE id = ?";

        try (Connection connexion = connexion();
             PreparedStatement requete = connexion.prepareStatement(sql)) {

            requete.setInt(1, id);

            if (requete.executeUpdate() == 0) {
                throw new EntiteIntrouvableException(
                    "Utilisateur introuvable : id=" + id);
            }
        } catch (SQLException e) {
            throw traduireErreurSql("Impossible de supprimer l'utilisateur.", e);
        }
    }

    private RuntimeException traduireErreurSql(String messageParDefaut, SQLException exception) {
        String msg = exception.getMessage() == null ? "" : exception.getMessage();
        String msgLower = msg.toLowerCase();

        if (msgLower.contains("idx_utilisateur_unique_admin")
            || msgLower.contains("utilisateur.role")) {
            return new RegleMetierException(
                "L'application doit posséder exactement un compte administrateur.");
        }
        if (msgLower.contains("utilisateur.username")) {
            return new RegleMetierException("Ce nom d'utilisateur est déjà utilisé.");
        }
        if (msgLower.contains("utilisateur.email")) {
            return new RegleMetierException("Cette adresse e-mail est déjà utilisée.");
        }
        if (msgLower.contains("administrateur ne peut pas être supprimé")) {
            return new RegleMetierException("Le compte administrateur ne peut pas être supprimé.");
        }
        if (msgLower.contains("administrateur ne peut pas être rétrogradé")) {
            return new RegleMetierException(
                "Le compte administrateur ne peut pas être rétrogradé ou désactivé.");
        }
        if (msgLower.contains("ne peut pas être promu administrateur")) {
            return new RegleMetierException("Un utilisateur ne peut pas être promu administrateur.");
        }
        if (msgLower.contains("foreign key constraint failed")) {
            return new RegleMetierException(
                "Ce compte est lié à des opérations existantes et ne peut pas être supprimé.");
        }
        return new PharmacieException(messageParDefaut, exception);
    }

    private Utilisateur mapper(ResultSet resultat) throws SQLException {
        return new Utilisateur(
            resultat.getInt("id"),
            resultat.getString("username"),
            resultat.getString("nom"),
            resultat.getString("prenom"),
            resultat.getString("adresse"),
            resultat.getString("email"),
            resultat.getString("mot_de_passe_hash"),
            Role.valueOf(resultat.getString("role")),
            resultat.getInt("doit_changer_mdp") != 0,
            resultat.getInt("actif") != 0
        );
    }

    private String valeurOuVide(String valeur) {
        return valeur == null ? "" : valeur.trim();
    }

    private void definirTexteOptionnel(PreparedStatement requete, int index, String valeur)
        throws SQLException {
        if (valeur == null || valeur.isBlank()) {
            requete.setNull(index, Types.VARCHAR);
        } else {
            requete.setString(index, valeur.trim());
        }
    }
}
