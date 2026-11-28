package com.pharmacie.service;

import com.pharmacie.model.Vente;
import com.pharmacie.model.Panier;

import java.util.List;
import java.time.LocalDate;

public interface VenteService {

    // Valider une vente
    Vente validerVente(Panier panier, int utilisateur_id, Integer client_id);

//deroulement de validervente : 1 / verifier que le panier n est pas vide , 2/ verifier la dispo des produits dans le stock , 3/calculer le montant total ,  4/creer et enregistrer la ventre avec VENTEDAO ,/recuperer l id genere , 5/enregistrer les lignes avec LIGNEVENTEDAO , 6/deduire les quantites quantites du stock avec stockService.prelever() ie mettre a jour le stock  , 7/generer le ticket avec TICKETSERVICE  , 8/retourner la vente cree
//Donc VenteDao , LigneVneteDAO , StockDAO , TicketService

    // Annuler une vente deja enregistree
    void annulerVente(int vente_id, int annule_par_id, String motif);
    //aura besoin de : recuperer la vente , verifier son statut , restaurer le stock , enregistrer les infos d annulation 
    //Donc VenteDao , 



    // Consulter toutes les informations d'une vente
    Vente consulterVente(int vente_id);

    // Consulter l'historique et rechercher des ventes par critere 
    List<Vente> rechercherVentes(Integer vente_id ,String Client_nom ,LocalDate dateDebut,LocalDate dateFin);

}
