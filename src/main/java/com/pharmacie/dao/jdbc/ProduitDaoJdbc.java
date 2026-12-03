package com.pharmacie.dao.jdbc;

import com.pharmacie.dao.ProduitDao;
import com.pharmacie.model.Medicament;
import com.pharmacie.model.Parapharmacie;
import com.pharmacie.model.Produit;
import com.pharmacie.config.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class ProduitDaoJdbc implements ProduitDao {
    private final DatabaseConnection databaseConnection;

    public ProduitDaoJdbc(DatabaseConnection databaseConnection) {
        this.databaseConnection = Objects.requireNonNull(
                databaseConnection,
                "La connexion à la base est obligatoire"
        );
    }

    private Produit convertirResultSetEnProduit(ResultSet resultSet)
            throws SQLException {

        String type = resultSet.getString("type");

        if ("MEDICAMENT".equals(type)) {
            return new Medicament(
                    resultSet.getInt("id"),
                    resultSet.getString("nom"),
                    resultSet.getString("description"),
                    resultSet.getBigDecimal("prix_vente"),
                    resultSet.getInt("seuil_alerte"),
                    resultSet.getBoolean("actif"),
                    resultSet.getBoolean("sur_ordonnance")
            );
        }

        else if ("PARAPHARMACIE".equals(type)) {
            return new Parapharmacie(
                    resultSet.getInt("id"),
                    resultSet.getString("nom"),
                    resultSet.getString("description"),
                    resultSet.getBigDecimal("prix_vente"),
                    resultSet.getInt("seuil_alerte"),
                    resultSet.getBoolean("actif")
            );
        }

        throw new SQLException("Type de produit inconnu : " + type);
    }

    @Override
    public Produit enregistrer(Produit produit) {

        Objects.requireNonNull(produit, "Le produit ne peut pas être null");

        String sql = """
            INSERT INTO produit
            (type, nom, description, prix_vente, seuil_alerte, actif, sur_ordonnance)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            RETURNING id
            """;

        try (Connection connection = databaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            //Type du produit
            if (produit instanceof Medicament) {
                statement.setString(1, "MEDICAMENT");
            } else if (produit instanceof Parapharmacie) {
                statement.setString(1, "PARAPHARMACIE");
            } else {
                throw new IllegalArgumentException("Type de produit inconnu");
            }

            //Attributs communs
            statement.setString(2, produit.getNom());
            statement.setString(3, produit.getDescription());
            statement.setBigDecimal(4, produit.getPrixVente());
            statement.setInt(5, produit.getSeuilAlerte());
            statement.setBoolean(6, produit.isActif());

            //Attribut spécifique au médicament
            if (produit instanceof Medicament medicament) {
                statement.setBoolean(7, medicament.isSurOrdonnance());
            } else {
                statement.setNull(7, Types.INTEGER);
            }

            //Exécuter INSERT et récupérer l'identifiant
            try (ResultSet resultSet = statement.executeQuery()) {

                if (!resultSet.next()) {
                    throw new SQLException("Aucun identifiant généré");
                }

                int id = resultSet.getInt("id");

                //Reconstruire le produit avec son ID
                if (produit instanceof Medicament medicament) {
                    return new Medicament(
                            id,
                            medicament.getNom(),
                            medicament.getDescription(),
                            medicament.getPrixVente(),
                            medicament.getSeuilAlerte(),
                            medicament.isActif(),
                            medicament.isSurOrdonnance()
                    );
                } else if (produit instanceof Parapharmacie parapharmacie) {
                    return new Parapharmacie(
                            id,
                            parapharmacie.getNom(),
                            parapharmacie.getDescription(),
                            parapharmacie.getPrixVente(),
                            parapharmacie.getSeuilAlerte(),
                            parapharmacie.isActif()
                    );
                }

                throw new IllegalArgumentException("Type de produit inconnu");
            }

        } catch (SQLException e) {
            throw new RuntimeException(
                    "Erreur lors de l'enregistrement du produit", e
            );
        }
    }

    @Override
    public void mettreAJour(Produit produit) {
        Objects.requireNonNull(produit,"Le produit ne peut pas être null");
        String sql = """
                UPDATE produit
                SET nom = ?,
                    description = ?,
                    prix_vente = ?,
                    seuil_alerte = ?,
                    actif = ?,
                    sur_ordonnance = ?
                WHERE id = ?
                """;

        if (produit.getId() <= 0) throw new IllegalArgumentException("ID doit etre strictement positif");
        int id = produit.getId();

        try(Connection connection = databaseConnection.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)){

            statement.setString(1,produit.getNom());
            statement.setString(2, produit.getDescription());
            statement.setBigDecimal(3,produit.getPrixVente());
            statement.setInt(4,produit.getSeuilAlerte());
            statement.setBoolean(5, produit.isActif());
            statement.setInt(7,id);
            if (produit instanceof Medicament medicament){
                statement.setBoolean(6, medicament.isSurOrdonnance());
            }else if (produit instanceof Parapharmacie){
                statement.setNull(6,Types.INTEGER);
            } else {
                throw new IllegalArgumentException("Type de produit inconnu");
            }

            if(statement.executeUpdate() != 1){
                throw new RuntimeException("Produit introuvable ou modification impossible");
            }

        }catch(SQLException e){
            throw new RuntimeException("Erreur lors de la modification du produit", e);
        }
    }

    @Override
    public Produit trouverParId(int id) {
        if (id <= 0) throw new IllegalArgumentException("Id doit etre strictement positif");
        String sql = """
                SELECT * from produit where id = ? 
                """;
        try (Connection connection = databaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }
                return convertirResultSetEnProduit(resultSet);

            }

        }catch (SQLException e) {
            throw new RuntimeException("Erreur lors de la recherche du produit", e);
        }
    }

    @Override
    public List<Produit> rechercher(String texte, boolean actifsSeulement) {
        if (texte == null) {
            texte = "";
        }

        texte = texte.trim();

        List<Produit> produits = new ArrayList<>();
        String sql_actifs = """
                SELECT * FROM produit WHERE nom LIKE ? AND actif = 1
                """;
        String sql_tous = """
                SELECT * FROM produit WHERE nom LIKE ?
                """;
        String sql;
        if (actifsSeulement) {
            sql = sql_actifs;
        } else {
            sql = sql_tous;
        }
        try(Connection connection = databaseConnection.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)){
            statement.setString(1,"%" + texte + "%");
            try(ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    produits.add(convertirResultSetEnProduit(resultSet));
                }
            }

        }catch(SQLException e){
            throw new RuntimeException("Erreur lors de la recherche des produits", e);
        }

        return produits;
    }

    @Override
    public List<Produit> listerTous() {

        List<Produit> produits = new ArrayList<>();
        String sql = """
            SELECT * FROM produit
        """;
        try(Connection connection = databaseConnection.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)){
            try(ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    produits.add(convertirResultSetEnProduit(resultSet));
                }
            }

        }catch(SQLException e){
            throw new RuntimeException("Erreur lors de la récupération des produits", e);
        }

        return produits;
    }
}

