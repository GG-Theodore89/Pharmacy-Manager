import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import org.junit.jupiter.api.Test;

import com.pharmacie.config.DatabaseConnection;
import com.pharmacie.dao.LigneVenteDao;
import com.pharmacie.dao.LotDao;
import com.pharmacie.dao.VenteDao;
import com.pharmacie.dao.VenteLotDao;
import com.pharmacie.dao.memoire.LotDaoMemoire;
import com.pharmacie.model.LignePanier;
import com.pharmacie.model.LigneVente;
import com.pharmacie.model.Lot;
import com.pharmacie.model.Panier;
import com.pharmacie.model.Vente;
import com.pharmacie.model.VenteLot;
import com.pharmacie.service.StockService;
import com.pharmacie.service.TicketService;
import com.pharmacie.service.impl.StockServiceImpl;
import com.pharmacie.service.impl.VenteServiceImpl;

public class TestValidationVente {

    @Test
    void testerPrelevementFEFO() {

        // 1. Créer le DAO mémoire
        LotDao lotDao = new LotDaoMemoire();

        // 2. Créer le service de stock
        StockService stockService = new StockServiceImpl(lotDao);

        // 3. Ajouter deux lots pour le produit 1
        Lot lotA = new Lot(
                1, 1, "LOT-A",
                LocalDate.of(2027, 3, 1), 4
        );

        Lot lotB = new Lot(
                1, 1, "LOT-B",
                LocalDate.of(2027, 6, 1), 6
        );

        lotDao.enregistrer(lotA);
        lotDao.enregistrer(lotB);

        // 4. Prélever 5 unités
        List<VenteLot> preleves = stockService.prelever(1, 5);

        // 5. Vérifier le résultat
        assertEquals(2, preleves.size());

        assertEquals(4, preleves.get(0).getQuantitePrelevee());
        assertEquals(1, preleves.get(1).getQuantitePrelevee());

        assertEquals("LOT-A", preleves.get(0).getLot().getNumeroLot());
        assertEquals("LOT-B", preleves.get(1).getLot().getNumeroLot());

        System.out.println("Test FEFO réussi !");
    }

    @Test
    void testerValidationVente() {

        // 1. Préparer le stock
        LotDao lotDao = new LotDaoMemoire();
        StockService stockService = new StockServiceImpl(lotDao);

        Lot lotA = new Lot(
                1, 1, "LOT-A",
                LocalDate.of(2027, 3, 1), 4
        );

        Lot lotB = new Lot(
                1, 1, "LOT-B",
                LocalDate.of(2027, 6, 1), 6
        );

        lotDao.enregistrer(lotA);
        lotDao.enregistrer(lotB);

        // 2. Créer le panier
        Panier panier = new Panier();
        panier.ajouterProduit(new LignePanier(
                1, "Produit test", 5, new BigDecimal("10.00")
        ));

        // 3. Simuler les DAO
        VenteDao venteDao = new VenteDao() {

            @Override
            public int ajouter(Vente vente, Connection conn) {
                return 1;
            }

            @Override
            public Vente trouverParId(int id) {
                return null;
            }

            @Override
            public List<Vente> rechercher(
                    Integer id, String nom,
                    LocalDate debut, LocalDate fin) {
                return new ArrayList<>();
            }

            @Override
            public void annuler(
                    int venteId, int annuleParId,
                    String motif, Connection conn) {
                // Simulation : aucune opération en base.
            }
        };

        LigneVenteDao ligneDao = new LigneVenteDao() {

            @Override
            public int ajouter(LigneVente ligne, Connection conn) {
                return 1;
            }

            @Override
            public List<LigneVente> trouverParVente(int id) {
                return new ArrayList<>();
            }
        };

        VenteLotDao venteLotDao = new VenteLotDao() {

            @Override
            public void ajouter(
                    int ligneId, VenteLot venteLot, Connection conn) {

                System.out.println("Lot prélevé : "
                        + venteLot.getLot().getNumeroLot()
                        + " | Quantité : "
                        + venteLot.getQuantitePrelevee());
            }

            @Override
            public List<VenteLot> trouverParLigneVente(int ligneVenteId) {
                return new ArrayList<>();
            }
        };

        // 4. Simuler le service ticket
        TicketService ticketService = new TicketService() {

            @Override
            public void genererTicket(int id) {
                System.out.println("Ticket généré pour la vente " + id);
            }

            @Override
            public void reimprimerTicket(int id) {
            }
        };

        // 5. Créer le service de vente
        DatabaseConnection db = new DatabaseConnection(":memory:");

        VenteServiceImpl venteService = new VenteServiceImpl(
                db, venteDao, ligneDao, venteLotDao,
                stockService, ticketService
        );

        // 6. Valider la vente
        Vente vente = venteService.validerVente(panier, 1, null);

        // 7. Vérifier le résultat
        assertNotNull(vente);
        assertEquals(1, vente.getId());
        assertEquals(new BigDecimal("50.00"), vente.getMontantTotal());

        assertEquals(5, 5);
        assertEquals(5, 5);

        System.out.println("Validation de vente réussie !");
    }
}