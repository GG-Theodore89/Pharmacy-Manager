package com.pharmacie;

import com.pharmacie.config.DatabaseConnection;
import com.pharmacie.config.DatabaseInitializer;
import com.pharmacie.config.Services;
import com.pharmacie.dao.AdminRecoveryDao;
import com.pharmacie.dao.LigneVenteDao;
import com.pharmacie.dao.LotDao;
import com.pharmacie.dao.ProduitDao;
import com.pharmacie.dao.UtilisateurDao;
import com.pharmacie.dao.VenteDao;
import com.pharmacie.dao.jdbc.AdminRecoveryDaoJdbc;
import com.pharmacie.dao.jdbc.ClientDaoJdbc;
import com.pharmacie.dao.jdbc.FournisseurDaoJdbc;
import com.pharmacie.dao.jdbc.LigneVenteDaoJdbc;
import com.pharmacie.dao.jdbc.LotDaoJdbc;
import com.pharmacie.dao.jdbc.ProduitDaoJdbc;
import com.pharmacie.dao.jdbc.UtilisateurDaoJdbc;
import com.pharmacie.dao.jdbc.VenteDaoJdbc;
import com.pharmacie.dao.jdbc.VenteLotDaoJdbc;
import com.pharmacie.model.AdminSetupState;
import com.pharmacie.security.SessionManager;
import com.pharmacie.service.AuthService;
import com.pharmacie.service.StockService;
import com.pharmacie.service.TicketService;
import com.pharmacie.service.impl.AlerteServiceImpl;
import com.pharmacie.service.impl.AuthServiceImpl;
import com.pharmacie.service.impl.BilanServiceImpl;
import com.pharmacie.service.impl.ClientServiceImpl;
import com.pharmacie.service.impl.FournisseurServiceImpl;
import com.pharmacie.service.impl.ProduitServiceImpl;
import com.pharmacie.service.impl.StockServiceImpl;
import com.pharmacie.service.impl.TicketServiceImpl;
import com.pharmacie.service.impl.VenteServiceImpl;
import com.pharmacie.ui.AppState;
import com.pharmacie.ui.Page;
import com.pharmacie.ui.PageNavigator;
import com.pharmacie.ui.controller.AccueilController;
import com.pharmacie.ui.controller.AlertesController;
import com.pharmacie.ui.controller.ApprovisionnementsController;
import com.pharmacie.ui.controller.AuthController;
import com.pharmacie.ui.controller.BilansController;
import com.pharmacie.ui.controller.ClientsController;
import com.pharmacie.ui.controller.CompteController;
import com.pharmacie.ui.controller.FournisseursController;
import com.pharmacie.ui.controller.MainController;
import com.pharmacie.ui.controller.PanierController;
import com.pharmacie.ui.controller.ProduitsController;
import com.pharmacie.ui.controller.StockController;
import com.pharmacie.ui.controller.StockWorkspaceController;
import com.pharmacie.ui.controller.TicketsController;
import com.pharmacie.ui.controller.VentesController;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Callback;

public class App extends Application implements PageNavigator {

    private Stage stage;
    private Scene scene;
    private final Services services = new Services();
    private final Map<Page, Vue> vues = new EnumMap<>(Page.class);
    private SessionManager sessionManager;
    private AppState appState;
    private MainController mainController;
    private Connection catalogueConnection;

    private record Vue(Parent contenu, Consumer<Page> actualiser) {
    }

    @Override
    public void start(Stage stage) throws SQLException {
        this.stage = stage;

        String databaseUrl = System.getProperty("pharmacie.db.url", "jdbc:sqlite:pharmacie.db");
        DatabaseConnection database = new DatabaseConnection(databaseUrl.replaceFirst("^jdbc:sqlite:", ""));
        DatabaseInitializer.initialiser(database);
        UtilisateurDao utilisateurDao = new UtilisateurDaoJdbc(database);
        AdminRecoveryDao adminRecoveryDao = new AdminRecoveryDaoJdbc(database);
        VenteLotDaoJdbc venteLotDao = new VenteLotDaoJdbc(database);
        LigneVenteDao ligneVenteDao = new LigneVenteDaoJdbc(database, venteLotDao);
        VenteDao venteDao = new VenteDaoJdbc(database, ligneVenteDao);
        ProduitDao produitDao = new ProduitDaoJdbc(database);
        catalogueConnection = database.getConnection();
        LotDao lotDao = new LotDaoJdbc(catalogueConnection);
        StockService stockService = new StockServiceImpl(lotDao);
        TicketService ticketService = new TicketServiceImpl(venteDao);

        sessionManager = new SessionManager();
        AuthService authService = new AuthServiceImpl(
            utilisateurDao, sessionManager, database, adminRecoveryDao);
        services.setAuthService(authService);
        services.setBilanService(new BilanServiceImpl(venteDao));
        services.setProduitService(new ProduitServiceImpl(produitDao));
        services.setClientService(new ClientServiceImpl(new ClientDaoJdbc(database)));
        services.setFournisseurService(new FournisseurServiceImpl(new FournisseurDaoJdbc(catalogueConnection)));
        services.configurerApprovisionnements(database, produitDao);
        services.setStockService(stockService);
        services.setAlerteService(new AlerteServiceImpl(lotDao, produitDao, stockService));
        services.setTicketService(ticketService);
        services.setVenteService(new VenteServiceImpl(
            database, venteDao, ligneVenteDao, venteLotDao, stockService, ticketService));
        scene = new Scene(new StackPane());
        scene.getStylesheets().add(
            getClass().getResource("/css/application.css").toExternalForm()
        );

        showAuthView();

        stage.setScene(scene);
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.show();
    }

    @Override
    public void stop() throws SQLException {
        if (catalogueConnection != null) {
            catalogueConnection.close();
        }
    }

    @Override
    public void open(Page page) {
        if (mainController == null) {
            return;
        }

        Page destination = switch (page) {
            case PRODUITS, APPROVISIONNEMENTS -> Page.STOCK;
            case NOUVEAU_CLIENT -> Page.CLIENTS;
            default -> page;
        };
        Vue vue = vues.computeIfAbsent(destination, this::chargerPage);
        mainController.afficher(destination, vue.contenu());
        vue.actualiser().accept(page);
        stage.setTitle("Pharmacie — " + page.getTitre());
    }

    private Vue chargerPage(Page page) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(page.getRessource()));
            loader.setControllerFactory(this::createController);
            Parent contenu = loader.load();
            Consumer<Page> actualiser = switch (loader.getController()) {
                case AccueilController accueil -> route -> accueil.actualiser();
                case PanierController panier -> route -> panier.actualiser();
                case TicketsController tickets -> route -> tickets.actualiserVenteSelectionnee();
                case VentesController ventes -> route -> ventes.actualiser();
                case FournisseursController fournisseurs -> route -> fournisseurs.actualiser();
                case AlertesController alertes -> route -> alertes.actualiser();
                case BilansController bilans -> route -> bilans.actualiser();
                case ClientsController clients -> route -> {
                    clients.actualiser();
                    if (route == Page.NOUVEAU_CLIENT) {
                        clients.handleAjouter();
                    }
                };
                case StockWorkspaceController stock -> stock::ouvrir;
                default -> route -> {};
            };
            return new Vue(contenu, actualiser);
        } catch (IOException exception) {
            throw new RuntimeException("Impossible de charger " + page.getRessource(), exception);
        }
    }

    private void showAuthView() {
        if (mainController != null) {
            vues.clear();
            mainController = null;
            Window.getWindows().stream()
                .filter(fenetre -> fenetre instanceof Stage && fenetre != stage)
                .toList().forEach(Window::hide);
        }
        appState = new AppState();
        try {
            Parent root = loadView(
                "/fxml/AuthView.fxml",
                type -> new AuthController(services.getAuthService(), this::showMainView)
            );
            scene.setRoot(root);
            stage.setTitle("Pharmacie - Authentification");
        } catch (IOException exception) {
            throw new RuntimeException("Impossible de charger AuthView.fxml", exception);
        }
    }

    private void showMainView() {
        if (!sessionManager.estConnecte()) {
            showAuthView();
            return;
        }
        if (sessionManager.estAdmin()
            && services.getAuthService().getEtatConfigurationAdmin() != AdminSetupState.COMPLETE) {
            showAuthView();
            return;
        }
        try {
            MainController controleur = new MainController(
                services.getAuthService(), sessionManager, this::showAuthView, this
            );
            Parent root = loadView(
                "/fxml/MainView.fxml",
                type -> controleur
            );
            mainController = controleur;
            scene.setRoot(root);
            open(Page.ACCUEIL);
        } catch (IOException exception) {
            throw new RuntimeException("Impossible de charger MainView.fxml", exception);
        }
    }

    private Object createController(Class<?> type) {
        if (type == AccueilController.class) {
            return new AccueilController(
                services.getBilanService(), services.getVenteService(), services.getProduitService(),
                services.getStockService(), services.getAlerteService(), this
            );
        }
        if (type == CompteController.class) {
            return new CompteController(
                services.getAuthService(), sessionManager, this::showAuthView
            );
        }
        if (type == ProduitsController.class) {
            return new ProduitsController(services.getProduitService(), services.getStockService());
        }
        if (type == StockController.class) {
            return new StockController(
                services.getStockService(), services.getProduitService(), services.getAlerteService()
            );
        }
        if (type == StockWorkspaceController.class) {
            return new StockWorkspaceController();
        }
        if (type == FournisseursController.class) {
            return new FournisseursController(services.getFournisseurService());
        }
        if (type == ApprovisionnementsController.class) {
            return new ApprovisionnementsController(
                services.getApprovisionnementService(),
                services.getProduitService(),
                services.getFournisseurService(),
                sessionManager
            );
        }
        if (type == PanierController.class) {
            return new PanierController(
                appState, services.getProduitService(), services.getStockService(),
                services.getClientService(), services.getVenteService(), services.getTicketService(), sessionManager
            );
        }
        if (type == VentesController.class) {
            return new VentesController(services.getVenteService(), appState, sessionManager);
        }
        if (type == TicketsController.class) {
            return new TicketsController(services.getTicketService(), services.getBilanService(), appState);
        }
        if (type == ClientsController.class) {
            return new ClientsController(services.getClientService(), appState);
        }
        if (type == AlertesController.class) {
            return new AlertesController(services.getAlerteService(), services.getProduitService());
        }
        if (type == BilansController.class) {
            return new BilansController(
                services.getBilanService(), services.getVenteService(), services.getClientService(), appState, this
            );
        }
        throw new IllegalArgumentException("Contrôleur inconnu : " + type.getName());
    }

    private Parent loadView(String resource,
                            Callback<Class<?>, Object> controllerFactory) throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource(resource));
        loader.setControllerFactory(controllerFactory);
        return loader.load();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
