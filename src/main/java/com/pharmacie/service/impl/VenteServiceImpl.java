package com.pharmacie.service.impl;

import com.pharmacie.service.VenteService;
<<<<<<< Updated upstream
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
=======
import com.pharmacie.dao.LigneVenteDao;
import com.pharmacie.dao.VenteLotDao;

import com.pharmacie.config.DatabaseConnection;
import java.sql.Connection;
import java.sql.SQLException;


public class VenteServiceImpl implements VenteService {

    private static final boolean TRANSACTION_VENTE_IMPLEMENTEE = false;

    private final DatabaseConnection databaseConnection;

    private VenteDao venteDAO;
    private LigneVenteDao ligneVenteDAO;
    private VenteLotDao venteLotDAO;
    
    private StockService stockService;
    private TicketService ticketService;

    public VenteServiceImpl(
        VenteDao venteDAO,
        LigneVenteDao ligneVenteDAO,
        VenteLotDao venteLotDAO,
        StockService stockService,
        TicketService ticketService) {

    this.venteDAO = venteDAO;
    this.ligneVenteDAO = ligneVenteDAO;
    this.venteLotDAO = venteLotDAO;
    this.stockService = stockService;
    this.ticketService = ticketService;
    }

    @Override
public Vente validerVente(Panier panier, int utilisateur_id, Integer client_id) {

    // 1. Vérifier que le panier n'est pas vide
    if (panier == null || panier.getLignes().isEmpty()) {
        throw new IllegalArgumentException("Le panier est vide !");
    }

    // 2. Vérifier la disponibilité du stock
    for (LignePanier ligne : panier.getLignes()) {
        boolean disponible = stockService.verifierDisponibilite(
            ligne.getProduitId(), ligne.getQuantite()
        );

        if (!disponible) {
            throw new IllegalArgumentException(
                "Stock insuffisant pour le produit : " + ligne.getNom()
            );
        }
    }

    // 3. Calculer le montant total
    BigDecimal montantTotal = panier.calculerTotal();

    // 4. Créer une vente
    Vente vente = new Vente(
        LocalDateTime.now(), montantTotal, utilisateur_id, client_id
    );

    // 5. Démarrer une transaction
    try (Connection conn = databaseConnection.getConnection()) {

        conn.setAutoCommit(false);

        try {
            // Enregistrer la vente
            int vente_id = venteDAO.ajouter(vente, conn);
            vente.setId(vente_id);

            // Traiter chaque ligne du panier
            for (LignePanier ligne : panier.getLignes()) {

                // Créer une ligne de vente
                LigneVente ligneVente = new LigneVente(
                    vente.getId(),
                    ligne.getProduitId(),
                    ligne.getQuantite(),
                    ligne.getPrixUnitaire()
                );

                // Prélever les lots selon FEFO
                List<VenteLot> preleves = stockService.prelever(
                    ligne.getProduitId(), ligne.getQuantite()
                );

                // Vérifier que le prélèvement a réussi
                if (preleves.isEmpty()) {
                    throw new RuntimeException(
                        "Échec du prélèvement pour le produit : " + ligne.getNom()
                    );
                }

                // Associer les lots à la ligne de vente
                ligneVente.getVenteLots().addAll(preleves);

                // Ajouter la ligne à la vente
                vente.getLignes().add(ligneVente);

                // Enregistrer la ligne dans la base
                int ligneVenteId = ligneVenteDAO.ajouter(
                    ligneVente, conn
                );

                // Affecter l'identifiant généré à la ligne
                ligneVente.setId(ligneVenteId);

                // Enregistrer chaque lot prélevé
                for (VenteLot venteLot : preleves) {
                    venteLotDAO.ajouter(
                        ligneVenteId, venteLot, conn
                    );
                }
            }

            // Confirmer la transaction
            conn.commit();

        } catch (Exception e) {

            // Annuler les opérations SQL
            try {
                conn.rollback();
            } catch (SQLException rollbackException) {
                e.addSuppressed(rollbackException);
            }

            // Restituer les quantités déjà prélevées
            try {
                stockService.restituer(vente);
            } catch (Exception restitutionException) {
                e.addSuppressed(restitutionException);
            }

            throw new RuntimeException(
                "Erreur lors de la validation de la vente.", e
            );
        }

    } catch (SQLException e) {
        throw new RuntimeException(
            "Erreur lors de la connexion à la base de données.", e
        );
    }

    // 6. Générer le ticket après confirmation de la vente
    ticketService.genererTicket(vente.getId());

    // 7. Retourner la vente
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
>>>>>>> Stashed changes
