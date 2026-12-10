package com.pharmacie.dao.jdbc;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.pharmacie.config.DatabaseConnection;
import com.pharmacie.dao.VenteLotDao;
import com.pharmacie.model.Lot;
import com.pharmacie.model.VenteLot;
public class VenteLotDaoJdbc implements VenteLotDao {
    private final DatabaseConnection databaseConnection;
    public VenteLotDaoJdbc(DatabaseConnection databaseConnection) {
    this.databaseConnection = databaseConnection;
}
    @Override
    public void ajouter(int ligneVenteId, VenteLot venteLot, Connection conn) {

        String sql = "INSERT INTO vente_lot "
                   + "(ligne_vente_id, lot_id, quantite_prelevee) "
                   + "VALUES (?, ?, ?)";

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, ligneVenteId);
            stmt.setInt(2, venteLot.getLot().getId());
            stmt.setInt(3, venteLot.getQuantitePrelevee());

            stmt.executeUpdate();

        } catch (SQLException e) {
            throw new RuntimeException(
                "Erreur lors de l'enregistrement du lot prélevé.", e
            );
        }
    }
    @Override
public List<VenteLot> trouverParLigneVente(int ligneVenteId) {

    String sql = """
        SELECT vl.ligne_vente_id,
               vl.lot_id,
               vl.quantite_prelevee,
               l.approvisionnement_id,
               l.produit_id,
               l.numero_lot,
               l.date_peremption,
               l.quantite_initiale,
               l.quantite_disponible
        FROM vente_lot vl
        JOIN lot l ON vl.lot_id = l.id
        WHERE vl.ligne_vente_id = ?
        """;

    List<VenteLot> venteLots = new ArrayList<>();

    try (Connection conn = databaseConnection.getConnection();
         PreparedStatement stmt = conn.prepareStatement(sql)) {

        stmt.setInt(1, ligneVenteId);

        try (ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {

                Lot lot = new Lot(
                    rs.getInt("lot_id"),
                    rs.getInt("approvisionnement_id"),
                    rs.getInt("produit_id"),
                    rs.getString("numero_lot"),
                    LocalDate.parse(rs.getString("date_peremption")),
                    rs.getInt("quantite_initiale"),
                    rs.getInt("quantite_disponible")
                );

                VenteLot venteLot = new VenteLot(
                    lot,
                    rs.getInt("quantite_prelevee")
                );

                venteLots.add(venteLot);
            }
        }

    } catch (SQLException e) {
        throw new RuntimeException(
            "Erreur lors de la récupération des lots de la ligne de vente.", e
        );
    }

    return venteLots;
}
}