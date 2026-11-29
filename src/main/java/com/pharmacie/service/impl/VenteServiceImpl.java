package com.pharmacie.service.impl;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.pharmacie.dao.VenteDao;
import com.pharmacie.model.LignePanier;
import com.pharmacie.model.LigneVente;
import com.pharmacie.model.Panier;
import com.pharmacie.model.Vente;
import com.pharmacie.service.StockService;
import com.pharmacie.service.TicketService;
import com.pharmacie.service.VenteService;

public class VenteServiceImpl implements VenteService {

    private static final boolean TRANSACTION_VENTE_IMPLEMENTEE = false;

    private VenteDao venteDAO;
    
    private StockService stockService;
    private TicketService ticketService;

    public VenteServiceImpl(VenteDao venteDAO, StockService stockService, TicketService ticketService) {
        this.venteDAO = venteDAO;
        this.stockService = stockService;
        this.ticketService = ticketService;
    }

    @Override
    public Vente validerVente(Panier panier , int utilisateur_id , Integer client_id){
        //1 verifier que le panier n'est pas vide 
        if(panier== null || panier.getLignes().isEmpty()){
            throw new IllegalArgumentException("Le panier est vide ! ");
        }
        //2 verifie disponibilite stock ,pour chaque ligne du panier on doit verifier que la quantite demandee est dipo dans les lots du produit
        for (LignePanier ligne : panier.getLignes()){
            boolean disponible=stockService.verifierDisponibilite(ligne.getProduitId(),ligne.getQuantite());
            if (!disponible){
                throw new IllegalArgumentException("Stock insuffisant pour le produit : "+ ligne.getNom());
            }



            int quantiteDisponible=stockService.calculerStock(ligne.getProduitId());
            if (ligne.getQuantite()>quantiteDisponible){
                throw new IllegalArgumentException("Stock insuffisant pour le produit : "+ ligne.getNom());
            }
        }


        
        // 3. Calculer le montant total du panier
        BigDecimal montantTotal = panier.calculerTotal();

        //4 creer et enregistrer la vente 
            //creer l objet vente 
        Vente vente = new Vente(LocalDateTime.now(), montantTotal, utilisateur_id, client_id);
        // Garder le brouillon ci-dessous inactif jusqu'au raccordement de la transaction.
        if (!TRANSACTION_VENTE_IMPLEMENTEE) {
            throw new UnsupportedOperationException("La validation d'une vente exige une transaction partagée avec le stock.");
        }
            //enregistrer la vente 
        int vente_id= venteDAO.ajouter(vente); //la methode ajouter()de venteDAO ajoute la vente dans la bdd et retourne son identifiant 
        vente.setId(vente_id) ;//on met a jour l objet java pour qu il possede cet identifiant cree par la bdd
    
        //5 enregistrer les lignes de vente avec LigneventeDAO
        for (LignePanier ligne : panier.getLignes()){
            //pour chaque ligne du panier on doit cree un objet LigneVente
            LigneVente lignevente = new LigneVente(vente_id,ligne.getProduitId(),ligne.getQuantite(),ligne.getPrixUnitaire());
            vente.getLignes().add(lignevente);
        }

        //6 Gestion de stock (FEFO)
        //on doit : recuperer les lots disponibles , les trier par date expiration , prelever les quantites necessaires , mettre a jour les quantite restante , enregistrer la rtracabilite dans ventelot 
            //recuperer les lots disponible pour chaque lignes du panier 
            for (LignePanier ligne : panier.getLignes()){

            }
        return vente;
    }

    @Override
    public void annulerVente(int vente_id, int annule_par_id, String motif) {
        throw new UnsupportedOperationException("L'annulation d'une vente exige une restitution du stock dans la même transaction.");
    }

    @Override
    public Vente consulterVente(int vente_id) {
        return venteDAO.trouverParId(vente_id);
    }

    @Override
    public List<Vente> rechercherVentes(Integer vente_id, String Client_nom, LocalDate dateDebut, LocalDate dateFin) {
        return venteDAO.rechercher(vente_id, Client_nom, dateDebut, dateFin);
    }

}
