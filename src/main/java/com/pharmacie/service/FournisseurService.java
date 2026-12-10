package com.pharmacie.service;

import com.pharmacie.dto.FournisseurForm;
import com.pharmacie.model.Fournisseur;

import java.util.List;


public interface FournisseurService {

    // Cree un fournisseur. Nom obligatoire et unique. 
    Fournisseur ajouter(FournisseurForm form);

    // Modifie un fournisseur existant. Le nom reste unique.
    Fournisseur modifier(int id, FournisseurForm form);

    // Marque le fournisseur inactif (il n'est jamais supprime).
    void desactiver(int id);

    // Remet un fournisseur inactif en service. 
    void reactiver(int id);

    // Tous les fournisseurs, actifs ou non, tries par nom . 
    List<Fournisseur> lister();

    // Seulement les fournisseurs actifs (liste deroulante d'un approvisionnement). 
    List<Fournisseur> listerActifs();
}