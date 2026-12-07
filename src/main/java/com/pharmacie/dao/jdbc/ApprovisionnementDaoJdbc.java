package com.pharmacie.dao.jdbc;

import com.pharmacie.dao.ApprovisionnementDao;
import com.pharmacie.model.Approvisionnement;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Implémentation JDBC du DAO des en-têtes d'approvisionnement. */
public class ApprovisionnementDaoJdbc implements ApprovisionnementDao {

    private static final String COLONNES =
            "id, utilisateur_id, date_approvisionnement, date_reception, fournisseur_id";

    /**
     * Connexion fournie par l'unité de travail. Ce DAO ne la ferme pas et ne
     * valide ni n'annule la transaction : le service pilote ces opérations.
     */
    private final Connection connection;

    public ApprovisionnementDaoJdbc(Connection connection) {
        this.connection = Objects.requireNonNull(
                connection,
                "La connexion JDBC est obligatoire."
        );
    }

    /**
     * Insère l'en-tête et retourne un nouvel objet contenant l'ID généré.
     * La liste de lots est vide à ce stade : le service enregistrera les lots
     * ensuite, avec l'identifiant renvoyé.
     */
    @Override
    public Approvisionnement enregistrer(Approvisionnement approvisionnement) {
        Objects.requireNonNull(approvisionnement, "L'approvisionnement est obligatoire.");

        if (approvisionnement.getId() != 0) {
            throw new IllegalArgumentException(
                    "Un nouvel approvisionnement doit avoir un ID égal à 0."
            );
        }
        if (approvisionnement.getUtilisateurId() <= 0) {
            throw new IllegalArgumentException(
                    "L'identifiant de l'utilisateur doit être positif."
            );
        }
        if (approvisionnement.getDateApprovisionnement() == null
                || approvisionnement.getDateReception() == null) {
            throw new IllegalArgumentException(
                    "Les dates d'approvisionnement et de réception sont obligatoires."
            );
        }
        Integer fournisseurId = approvisionnement.getFournisseurId();
        if (fournisseurId != null && fournisseurId <= 0) {
            throw new IllegalArgumentException(
                    "L'identifiant du fournisseur doit être positif."
            );
        }

        String sql = "INSERT INTO approvisionnement "
                + "(utilisateur_id, date_approvisionnement, date_reception, fournisseur_id) "
                + "VALUES (?, ?, ?, ?)";

        try (PreparedStatement statement = connection.prepareStatement(
                sql,
                Statement.RETURN_GENERATED_KEYS
        )) {
            statement.setInt(1, approvisionnement.getUtilisateurId());
            statement.setString(2, approvisionnement.getDateApprovisionnement().toString());
            statement.setString(3, approvisionnement.getDateReception().toString());
            if (fournisseurId == null) {
                statement.setNull(4, Types.INTEGER);
            } else {
                statement.setInt(4, fournisseurId);
            }

            if (statement.executeUpdate() != 1) {
                throw new SQLException(
                        "L'insertion n'a pas créé exactement un en-tête d'approvisionnement."
                );
            }

            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (!generatedKeys.next()) {
                    throw new SQLException(
                            "La base n'a pas renvoyé l'identifiant généré."
                    );
                }

                int id = generatedKeys.getInt(1);
                if (id <= 0) {
                    throw new SQLException(
                            "La base a renvoyé un identifiant d'approvisionnement invalide."
                    );
                }

                return new Approvisionnement(
                        id,
                        approvisionnement.getUtilisateurId(),
                        approvisionnement.getDateApprovisionnement(),
                        approvisionnement.getDateReception(),
                        fournisseurId,
                        List.of()
                );
            }
        } catch (SQLException e) {
            throw convertir(e, "enregistrement d'un approvisionnement");
        }
    }

    /** Charge les en-têtes sans lots ; le service les reconstitue avec LotDao. */
    @Override
    public List<Approvisionnement> listerTous() {
        String sql = "SELECT " + COLONNES + " FROM approvisionnement "
                + "ORDER BY date_approvisionnement DESC, id DESC";
        List<Approvisionnement> resultat = new ArrayList<>();

        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                int fournisseurValeur = resultSet.getInt("fournisseur_id");
                Integer fournisseurId = resultSet.wasNull() ? null : fournisseurValeur;

                resultat.add(new Approvisionnement(
                        resultSet.getInt("id"),
                        resultSet.getInt("utilisateur_id"),
                        lireDate(resultSet, "date_approvisionnement"),
                        lireDate(resultSet, "date_reception"),
                        fournisseurId,
                        List.of()
                ));
            }
            return resultat;
        } catch (SQLException e) {
            throw convertir(e, "lecture des approvisionnements");
        }
    }

    private LocalDate lireDate(ResultSet resultSet, String colonne) throws SQLException {
        String valeur = resultSet.getString(colonne);
        if (valeur == null) {
            throw new SQLException("La date " + colonne + " est absente.");
        }
        try {
            return LocalDate.parse(valeur);
        } catch (DateTimeParseException e) {
            throw new SQLException("La date " + colonne + " est invalide : " + valeur, e);
        }
    }

    /** Transforme les erreurs SQL en exceptions métier/techniques non vérifiées. */
    private RuntimeException convertir(SQLException e, String operation) {
        String message = e.getMessage() == null ? "" : e.getMessage();
        if (message.toLowerCase().contains("constraint")) {
            return new IllegalArgumentException(
                    "Données invalides (" + operation + ") : " + message,
                    e
            );
        }
        return new IllegalStateException(
                "Erreur de base de données (" + operation + ") : " + message,
                e
        );
    }
}
