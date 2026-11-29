package com.pharmacie.dao.impl;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import com.pharmacie.dao.VenteLotDao;
import com.pharmacie.model.VenteLot;

public class VenteLotDaoJdbc implements VenteLotDao {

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
}