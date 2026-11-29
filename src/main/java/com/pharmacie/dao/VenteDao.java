package com.pharmacie.dao;

import com.pharmacie.model.Vente;
import java.util.List;
import java.time.LocalDate;

public interface VenteDAO {

    // Enregistrer une nouvelle vente dans la bdd
    int ajouter(Vente vente, Connection conn);

    // Rechercher une vente par son identifiant
    Vente trouverParId(int vente_id);

    // Rechercher des ventes selon différents critères
    List<Vente> rechercher(Integer vente_id, String client_nom,
                           LocalDate dateDebut, LocalDate dateFin);
}