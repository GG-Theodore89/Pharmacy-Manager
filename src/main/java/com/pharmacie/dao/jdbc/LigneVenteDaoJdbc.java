package com.pharmacie.dao.jdbc;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.pharmacie.config.DatabaseConnection;
import com.pharmacie.dao.LigneVenteDao;
import com.pharmacie.dao.VenteLotDao;
import com.pharmacie.model.LigneVente;

public class LigneVenteDaoJdbc implements LigneVenteDao {
    private final DatabaseConnection databaseConnection;
private final VenteLotDao venteLotDao;

public LigneVenteDaoJdbc(DatabaseConnection databaseConnection,
                         VenteLotDao venteLotDao) {
    this.databaseConnection = databaseConnection;
    this.venteLotDao = venteLotDao;
}
@Override
public int ajouter(LigneVente ligne, Connection conn) {

    String sql = "INSERT INTO ligne_vente "
               + "(vente_id, produit_id, quantite, prix_unitaire) "
               + "VALUES (?, ?, ?, ?)";

    try (PreparedStatement stmt = conn.prepareStatement(
            sql, PreparedStatement.RETURN_GENERATED_KEYS)) {

        stmt.setInt(1, ligne.getVenteId());
        stmt.setInt(2, ligne.getProduitId());
        stmt.setInt(3, ligne.getQuantite());
        stmt.setBigDecimal(4, ligne.getPrixUnitaire());

        stmt.executeUpdate();

        try (ResultSet rs = stmt.getGeneratedKeys()) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        }

        throw new SQLException("Impossible de récupérer l'ID de la ligne.");

    } catch (SQLException e) {
        throw new RuntimeException(
            "Erreur lors de l'enregistrement de la ligne de vente.", e
        );
    }
}

@Override
public List<LigneVente> trouverParVente(int venteId) {

    String sql = "SELECT lv.*, p.nom AS nom_produit "
               + "FROM ligne_vente lv "
               + "JOIN produit p ON lv.produit_id = p.id "
               + "WHERE lv.vente_id = ?";

    List<LigneVente> lignes = new ArrayList<>();

    try (Connection conn = databaseConnection.getConnection();
         PreparedStatement stmt = conn.prepareStatement(sql)) {

        stmt.setInt(1, venteId);

        try (ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {

                LigneVente ligne = new LigneVente(
                    rs.getInt("vente_id"),
                    rs.getInt("produit_id"),
                    rs.getInt("quantite"),
                    rs.getBigDecimal("prix_unitaire")
                );

                ligne.setId(rs.getInt("id"));
                ligne.setNomProduit(rs.getString("nom_produit"));
                ligne.setLotsPreleves(venteLotDao.trouverParLigneVente(ligne.getId()));
                lignes.add(ligne);
            }
        }

    } catch (SQLException e) {
        throw new RuntimeException(
            "Erreur lors de la récupération des lignes de vente.", e
        );
    }

    return lignes;
}

}