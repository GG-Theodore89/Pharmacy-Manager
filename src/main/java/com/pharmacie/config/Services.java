package com.pharmacie.config;

import com.pharmacie.dao.ApprovisionnementDao;
import com.pharmacie.dao.LotDao;
import com.pharmacie.dao.ProduitDao;
import com.pharmacie.dao.jdbc.ApprovisionnementDaoJdbc;
import com.pharmacie.dao.jdbc.FournisseurDaoJdbc;
import com.pharmacie.dao.jdbc.LotDaoJdbc;
import com.pharmacie.exception.PharmacieException;
import com.pharmacie.service.AlerteService;
import com.pharmacie.service.ApprovisionnementService;
import com.pharmacie.service.AuthService;
import com.pharmacie.service.BilanService;
import com.pharmacie.service.ClientService;
import com.pharmacie.service.FournisseurService;
import com.pharmacie.service.ProduitService;
import com.pharmacie.service.StockService;
import com.pharmacie.service.TicketService;
import com.pharmacie.service.VenteService;
import com.pharmacie.service.impl.ApprovisionnementServiceImpl;
import com.pharmacie.transaction.ApprovisionnementUnitOfWork;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;

public final class Services {

    private AuthService authService = indisponible(AuthService.class);
    private ProduitService produitService = indisponible(ProduitService.class);
    private StockService stockService = indisponible(StockService.class);
    private ApprovisionnementService approvisionnementService =
        indisponible(ApprovisionnementService.class);
    private VenteService venteService = indisponible(VenteService.class);
    private TicketService ticketService = indisponible(TicketService.class);
    private ClientService clientService = indisponible(ClientService.class);
    private FournisseurService fournisseurService = indisponible(FournisseurService.class);
    private AlerteService alerteService = indisponible(AlerteService.class);
    private BilanService bilanService = indisponible(BilanService.class);

    public AuthService getAuthService() {
        return authService;
    }

    public void setAuthService(AuthService authService) {
        this.authService = authService;
    }

    public ProduitService getProduitService() {
        return produitService;
    }

    public void setProduitService(ProduitService produitService) {
        this.produitService = produitService;
    }

    public StockService getStockService() {
        return stockService;
    }

    public void setStockService(StockService stockService) {
        this.stockService = stockService;
    }

    public ApprovisionnementService getApprovisionnementService() {
        return approvisionnementService;
    }

    public void setApprovisionnementService(ApprovisionnementService approvisionnementService) {
        this.approvisionnementService = approvisionnementService;
    }

    public void configurerApprovisionnements(DatabaseConnection database, ProduitDao produitDao) {
        setApprovisionnementService(new ApprovisionnementServiceImpl(
            () -> ouvrirReception(database), produitDao));
    }

    private static ApprovisionnementUnitOfWork ouvrirReception(DatabaseConnection database) {
        try {
            Connection connexion = database.getConnection();
            try {
                connexion.setAutoCommit(false);
            } catch (SQLException exception) {
                try {
                    connexion.close();
                } catch (SQLException fermeture) {
                    exception.addSuppressed(fermeture);
                }
                throw exception;
            }
            return new ReceptionJdbc(connexion);
        } catch (SQLException exception) {
            throw new PharmacieException("Impossible d'ouvrir la transaction d'approvisionnement.", exception);
        }
    }

    private static final class ReceptionJdbc implements ApprovisionnementUnitOfWork {
        private final Connection connexion;
        private boolean terminee;

        private ReceptionJdbc(Connection connexion) {
            this.connexion = connexion;
        }

        @Override
        public ApprovisionnementDao approvisionnementDao() {
            return new ApprovisionnementDaoJdbc(connexion);
        }

        @Override
        public LotDao lotDao() {
            return new LotDaoJdbc(connexion);
        }

        @Override
        public boolean fournisseurExiste(int fournisseurId) {
            return new FournisseurDaoJdbc(connexion).trouverParId(fournisseurId).isPresent();
        }

        @Override
        public void commit() {
            try {
                connexion.commit();
                terminee = true;
            } catch (SQLException exception) {
                throw new PharmacieException("Impossible de valider la réception.", exception);
            }
        }

        @Override
        public void rollback() {
            try {
                connexion.rollback();
                terminee = true;
            } catch (SQLException exception) {
                throw new PharmacieException("Impossible d'annuler la réception.", exception);
            }
        }

        @Override
        public void close() {
            try (Connection ressource = connexion) {
                if (!terminee) {
                    rollback();
                }
            } catch (SQLException exception) {
                throw new PharmacieException("Impossible de fermer la connexion de réception.", exception);
            }
        }
    }

    public VenteService getVenteService() {
        return venteService;
    }

    public void setVenteService(VenteService venteService) {
        this.venteService = venteService;
    }

    public TicketService getTicketService() {
        return ticketService;
    }

    public void setTicketService(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    public ClientService getClientService() {
        return clientService;
    }

    public void setClientService(ClientService clientService) {
        this.clientService = clientService;
    }

    public FournisseurService getFournisseurService() {
        return fournisseurService;
    }

    public void setFournisseurService(FournisseurService fournisseurService) {
        this.fournisseurService = fournisseurService;
    }

    public AlerteService getAlerteService() {
        return alerteService;
    }

    public void setAlerteService(AlerteService alerteService) {
        this.alerteService = alerteService;
    }

    public BilanService getBilanService() {
        return bilanService;
    }

    public void setBilanService(BilanService bilanService) {
        this.bilanService = bilanService;
    }

    private static <T> T indisponible(Class<T> type) {
        return type.cast(Proxy.newProxyInstance(
            type.getClassLoader(),
            new Class<?>[]{type},
            (proxy, method, args) -> {
                if ("toString".equals(method.getName())) {
                    return "Service " + type.getSimpleName() + " non disponible";
                }
                if ("hashCode".equals(method.getName())) {
                    return System.identityHashCode(proxy);
                }
                if ("equals".equals(method.getName())) {
                    return proxy == args[0];
                }
                throw new PharmacieException(
                    "Le service " + type.getSimpleName() + " n'est pas encore implémenté."
                );
            }
        ));
    }
}
