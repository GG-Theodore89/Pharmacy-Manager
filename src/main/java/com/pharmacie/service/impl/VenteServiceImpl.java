package com.pharmacie.service.impl;

import com.pharmacie.service.VenteService;
import com.pharmacie.dao.VenteDAO;
import com.pharmacie.dao.LigneVenteDAO;
import com.pharmacie.dao.StockDAO;
import com.pharmacie.service.TicketService;

public class VenteServiceImpl implements VenteService {

    private VenteDAO venteDAO;
    private LigneVenteDAO ligneVenteDAO;
    private StockService stockService;
    private TicketService ticketService;

    @Override
    public Vente validerVente(Panier panier , int utilisateur_id , Integer client_id){
        //1 verifier que le panier n'est pas vide 
        if(panier== null || panier.getLignes().isEmpty()){
            throw new IllegalArgumentException("Le panier est vide ! ")
        }
        //2 verifie disponibilite stock ,pour chaque ligne du panier on doit verifier que la quantite demandee est dipo dans les lots du produit
        for (LignePanier ligne : panier.getLignes()){
            boolean disponible=stockService.verifierDisponibilite(ligne.getProduitId(),ligne.getQuantite());
            if (!disponible){
                throw new IllegalArgumentException("Stock insuffisant pour le produit : "+ ligne.getNom);
            }



            int quantiteDisponible=stockDAO.getQuantiteDisponible(ligne.getProduitId())
            if (ligne.getQuantite()>quantiteDisponible){
                throw new IllegalArgumentException("Stock insuffisant pour le produit : "+ ligne.getNom);
            }
        }


        
        // 3. Calculer le montant total du panier
        int montant_total_cents = panier.calculerTotalCents();

        //4 creer et enregistrer la vente 
            //creer l objet vente 
        Vente vente = new Vente(LocalDateTime.now(),montant_total_cents,statutVente.VALIDEE,utilisateur_id,client_id);
            //enregistrer la vente 
        int vente_id= venteDAO.ajouter(vente); //la methode ajouter()de venteDAO ajoute la vente dans la bdd et retourne son identifiant 
        vente.setId(vente_id) //on met a jour l objet java pour qu il possede cet identifiant cree par la bdd
    
        //5 enregistrer les lignes de vente avec LigneventeDAO
        for (LignePanier ligne : panier.getLignes()){
            //pour chaque ligne du panier on doit cree un objet LigneVente
            LigneVente lignevente = new LigneVente(vente_id,ligne.getProduitId(),ligne.getQuantite(),ligne.getPrixUnitaireCents());
            LigneVenteDAO.ajouter(lignevente);
        }

        //6 Gestion de stock (FEFO)
        //on doit : recuperer les lots disponibles , les trier par date expiration , prelever les quantites necessaires , mettre a jour les quantite restante , enregistrer la rtracabilite dans ventelot 
            //recuperer les lots disponible pour chaque lignes du panier 
            for (LignePanier ligne : panier.getLignes()){

            }
    }

}