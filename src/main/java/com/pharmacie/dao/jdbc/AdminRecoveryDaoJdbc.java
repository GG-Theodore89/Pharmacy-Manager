package com.pharmacie.dao.jdbc;

import com.pharmacie.config.DatabaseConnection;
import com.pharmacie.dao.AdminRecoveryDao;
import com.pharmacie.exception.PharmacieException;
import com.pharmacie.exception.RegleMetierException;
import com.pharmacie.model.AdminRecovery;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.util.Objects;

public class AdminRecoveryDaoJdbc implements AdminRecoveryDao {

    private static final String COLONNES =
        "id, utilisateur_id, recovery_code_hash, confirme, tentatives_echouees, verrouille_jusqua, mis_a_jour_le";

    private final DatabaseConnection databaseConnection;

    public AdminRecoveryDaoJdbc(DatabaseConnection databaseConnection) {
        this.databaseConnection = Objects.requireNonNull(
            databaseConnection, "Le fournisseur de connexion est obligatoire."
        );
    }

    @Override
    public AdminRecovery trouver() {
        try (Connection connection = databaseConnection.getConnection()) {
            return trouver(connection);
        } catch (SQLException e) {
            throw new PharmacieException("Impossible de lire les paramètres de récupération.", e);
        }
    }

    @Override
    public AdminRecovery trouver(Connection connection) {
        String sql = "SELECT " + COLONNES + " FROM admin_recovery WHERE id = 1";
        try (PreparedStatement requete = connection.prepareStatement(sql);
             ResultSet resultat = requete.executeQuery()) {
            return resultat.next() ? mapper(resultat) : null;
        } catch (SQLException e) {
            throw new PharmacieException("Impossible de lire les paramètres de récupération.", e);
        }
    }

    @Override
    public void enregistrerOuRemplacer(AdminRecovery recovery, Connection connection) {
        String sql = """
            INSERT INTO admin_recovery
                (id, utilisateur_id, recovery_code_hash, confirme, tentatives_echouees, verrouille_jusqua, mis_a_jour_le)
            VALUES (1, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                utilisateur_id = excluded.utilisateur_id,
                recovery_code_hash = excluded.recovery_code_hash,
                confirme = excluded.confirme,
                tentatives_echouees = excluded.tentatives_echouees,
                verrouille_jusqua = excluded.verrouille_jusqua,
                mis_a_jour_le = excluded.mis_a_jour_le
            """;
        try (PreparedStatement requete = connection.prepareStatement(sql)) {
            requete.setInt(1, recovery.getUtilisateurId());
            requete.setString(2, recovery.getRecoveryCodeHash());
            requete.setInt(3, recovery.isConfirme() ? 1 : 0);
            requete.setInt(4, recovery.getTentativesEchouees());
            if (recovery.getVerrouilleJusqua() == null) {
                requete.setNull(5, Types.VARCHAR);
            } else {
                requete.setString(5, recovery.getVerrouilleJusqua().toString());
            }
            requete.setString(6, recovery.getMisAJourLe().toString());
            requete.executeUpdate();
        } catch (SQLException e) {
            throw traduireErreurSql("Impossible d'enregistrer le code de récupération.", e);
        }
    }

    @Override
    public void marquerConfirme(Connection connection, Instant misAJourLe) {
        String sql = "UPDATE admin_recovery SET confirme = 1, mis_a_jour_le = ? WHERE id = 1";
        try (PreparedStatement requete = connection.prepareStatement(sql)) {
            requete.setString(1, misAJourLe.toString());
            if (requete.executeUpdate() == 0) {
                throw new RegleMetierException("Aucun code de récupération à confirmer.");
            }
        } catch (SQLException e) {
            throw traduireErreurSql("Impossible de confirmer le code de récupération.", e);
        }
    }

    @Override
    public void reinitialiserTentatives(Connection connection, Instant misAJourLe) {
        String sql = """
            UPDATE admin_recovery
            SET tentatives_echouees = 0, verrouille_jusqua = NULL, mis_a_jour_le = ?
            WHERE id = 1
            """;
        try (PreparedStatement requete = connection.prepareStatement(sql)) {
            requete.setString(1, misAJourLe.toString());
            requete.executeUpdate();
        } catch (SQLException e) {
            throw traduireErreurSql("Impossible de réinitialiser le compteur de tentatives.", e);
        }
    }

    @Override
    public void enregistrerEchecAtomique(Connection connection,
                                         int maxTentatives,
                                         Instant maintenant,
                                         Instant verrouilleJusquaSiAtteint) {
        String nowStr = maintenant.toString();
        String lockStr = verrouilleJusquaSiAtteint.toString();
        String sql = """
            UPDATE admin_recovery
            SET tentatives_echouees = CASE
                    WHEN verrouille_jusqua IS NOT NULL AND verrouille_jusqua <= ? THEN 1
                    ELSE tentatives_echouees + 1
                END,
                verrouille_jusqua = CASE
                    WHEN (CASE
                            WHEN verrouille_jusqua IS NOT NULL AND verrouille_jusqua <= ? THEN 1
                            ELSE tentatives_echouees + 1
                          END) >= ? THEN ?
                    ELSE NULL
                END,
                mis_a_jour_le = ?
            WHERE id = 1
            """;
        try (PreparedStatement requete = connection.prepareStatement(sql)) {
            requete.setString(1, nowStr);
            requete.setString(2, nowStr);
            requete.setInt(3, maxTentatives);
            requete.setString(4, lockStr);
            requete.setString(5, nowStr);
            requete.executeUpdate();
        } catch (SQLException e) {
            throw traduireErreurSql("Impossible de mettre à jour le compteur de tentatives.", e);
        }
    }

    private RuntimeException traduireErreurSql(String defaut, SQLException exception) {
        String msg = exception.getMessage() == null ? "" : exception.getMessage().toLowerCase();
        if (msg.contains("réservée à l'administrateur") || msg.contains("admin_recovery")) {
            return new RegleMetierException(
                "La récupération est strictement réservée au compte administrateur."
            );
        }
        return new PharmacieException(defaut, exception);
    }

    private AdminRecovery mapper(ResultSet rs) throws SQLException {
        String verrouStr = rs.getString("verrouille_jusqua");
        return new AdminRecovery(
            rs.getInt("id"),
            rs.getInt("utilisateur_id"),
            rs.getString("recovery_code_hash"),
            rs.getInt("confirme") != 0,
            rs.getInt("tentatives_echouees"),
            verrouStr == null || verrouStr.isBlank() ? null : Instant.parse(verrouStr),
            Instant.parse(rs.getString("mis_a_jour_le"))
        );
    }
}
