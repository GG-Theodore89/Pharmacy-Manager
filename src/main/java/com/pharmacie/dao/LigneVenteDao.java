package com.pharmacie.dao;

import java.sql.Connection;
import com.pharmacie.model.LigneVente;

public interface LigneVenteDao {

    int ajouter(LigneVente ligne, Connection conn);

    List<LigneVente> trouverParVente(int venteId);
}