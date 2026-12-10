package com.pharmacie.dao;

import java.sql.Connection;
import java.util.List;

import com.pharmacie.model.VenteLot;

public interface VenteLotDao {

    void ajouter(int ligneVenteId, VenteLot venteLot, Connection conn);

    List<VenteLot> trouverParLigneVente(int ligneVenteId);
}