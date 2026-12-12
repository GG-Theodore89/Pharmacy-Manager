package com.pharmacie.service.impl;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.pharmacie.config.DatabaseConnection;
import com.pharmacie.dao.LigneVenteDao;
import com.pharmacie.dao.VenteDao;
import com.pharmacie.dao.VenteLotDao;
import com.pharmacie.exception.VenteValideeSansTicketException;
import com.pharmacie.model.LignePanier;
import com.pharmacie.model.LigneVente;
import com.pharmacie.model.Panier;
import com.pharmacie.model.Vente;
import com.pharmacie.model.VenteLot;
import com.pharmacie.service.StockService;
import com.pharmacie.service.TicketService;
import com.pharmacie.service.VenteService;


public class VenteServiceImpl implements VenteService {

    private static final boolean TRANSACTION_VENTE_IMPLEMENTEE = false;

    private final DatabaseConnection databaseConnection;

    private VenteDao venteDAO;
    private LigneVenteDao ligneVenteDAO;
    private VenteLotDao venteLotDAO;
    
    private StockService stockService;
    private TicketService ticketService;

    public VenteServiceImpl(
        DatabaseConnection databaseConnection,
        VenteDao venteDAO,
        LigneVenteDao ligneVenteDAO,
        VenteLotDao venteLotDAO,
        StockService stockService,
        TicketService ticketService) {
    this.databaseConnection = databaseConnection;
    this.venteDAO = venteDAO;
    this.ligneVenteDAO = ligneVenteDAO;
    this.venteLotDAO = venteLotDAO;
    this.stockService = stockService;
    this.ticketService = ticketService;
    }

    private StockService stockDansTransaction(Connection conn) {
        return stockService instanceof StockServiceImpl stock
            ? stock.pourTransaction(conn)
            : stockService;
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
    boolean commitEffectue = false;
    try (Connection conn = databaseConnection.getConnection()) {

        conn.setAutoCommit(false);
        StockService stockVente = stockDansTransaction(conn);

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
                List<VenteLot> preleves = stockVente.prelever(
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
            commitEffectue = true;

        } catch (Exception e) {

            // Annuler les opérations SQL
            try {
                conn.rollback();
            } catch (SQLException rollbackException) {
                e.addSuppressed(rollbackException);
            }

            // Seul le stock hors JDBC a besoin d'une compensation après le rollback.
            if (stockVente == stockService) {
                try {
                    stockService.restituer(vente);
                } catch (Exception restitutionException) {
                    e.addSuppressed(restitutionException);
                }
            }

            throw new RuntimeException(
                "Erreur lors de la validation de la vente.", e
            );
        }

    } catch (SQLException e) {
        if (commitEffectue) {
            throw new VenteValideeSansTicketException(vente, e);
        }
        throw new RuntimeException(
            "Erreur lors de la connexion à la base de données.", e
        );
    }

    // 6. Générer le ticket après confirmation de la vente
    try {
        ticketService.genererTicket(vente.getId());
    } catch (RuntimeException e) {
        throw new VenteValideeSansTicketException(vente, e);
    }

    // 7. Retourner la vente
    return vente;
}

    
        //pour annuler une vente il faut :
        //recuperer la vente a partir de son id 
        //verifier qua le vente existe
        //recuperer ses lignes et les lots associes 
        //restituer les quantites dans leurs lost d'origine
        //enregistrer l annulation en base de donnees dans une transaction 
        //confirmer la transaction ou effectuer un rollback en cas d erreur 

    @Override
public void annulerVente(
        int vente_id,
        int annule_par_id,
        String motif) {

    // 1. Vérifier que la vente existe
    Vente vente = venteDAO.trouverParId(vente_id);

    if (vente == null) {
        throw new IllegalArgumentException("Vente introuvable.");
    }

    // 2. Vérifier les informations d'annulation
    if (motif == null || motif.isBlank()) {
        throw new IllegalArgumentException(
            "Le motif d'annulation est obligatoire."
        );
    }

    // 3. Vérifier que la vente contient des lignes
    if (vente.getLignes() == null || vente.getLignes().isEmpty()) {
        throw new IllegalStateException(
            "Impossible d'annuler une vente sans lignes."
        );
    }

    // 4. Démarrer la transaction
    try (Connection conn = databaseConnection.getConnection()) {

        conn.setAutoCommit(false);
        StockService stockVente = stockDansTransaction(conn);

        try {
            // 5. Mettre à jour le statut de la vente
            venteDAO.annuler(
                vente_id,
                annule_par_id,
                motif,
                conn
            );

            // 6. Restituer le stock
            stockVente.restituer(vente);

            // 7. Confirmer la transaction
            conn.commit();

        } catch (Exception e) {

            try {
                conn.rollback();
            } catch (SQLException rollbackException) {
                e.addSuppressed(rollbackException);
            }

            throw new RuntimeException(
                "Erreur lors de l'annulation de la vente.", e
            );
        }

    } catch (SQLException e) {
        throw new RuntimeException(
            "Erreur lors de la connexion à la base de données.", e
        );
    }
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
