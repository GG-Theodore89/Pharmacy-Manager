package com.pharmacie.dao;

import java.sql.Connection;
import com.pharmacie.model.VenteLot;

public interface VenteLotDao {

    void ajouter(int ligneVenteId, VenteLot venteLot, Connection conn);
}