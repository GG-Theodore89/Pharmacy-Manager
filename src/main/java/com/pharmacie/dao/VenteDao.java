package com.pharmacie.dao;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;

import com.pharmacie.model.Vente;
public interface VenteDao {

    // Enregistrer une nouvelle vente dans la bdd
    int ajouter(Vente vente, Connection conn);

    // Rechercher une vente par son identifiant
    Vente trouverParId(int vente_id);

    // Annuler une vente et enregistrer les informations d'annulation
    void annuler(int venteId,int annuleParId,String motif,Connection conn);

    // Rechercher des ventes selon différents critères
    List<Vente> rechercher(Integer vente_id, String client_nom,
                           LocalDate dateDebut, LocalDate dateFin);
}