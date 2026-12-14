package com.pharmacie.ui.controller;

import com.pharmacie.model.Utilisateur;
import com.pharmacie.security.SessionManager;
import com.pharmacie.service.AuthService;
import com.pharmacie.ui.Page;
import com.pharmacie.ui.PageNavigator;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public class MainController {

    private static final PseudoClass ACTIF = PseudoClass.getPseudoClass("active");

    private final AuthService authService;
    private final SessionManager sessionManager;
    private final Runnable onLogout;
    private final PageNavigator navigator;

    @FXML private Label utilisateurLabel;
    @FXML private VBox navigation;
    @FXML private StackPane workspace;
    @FXML private HBox barreContexte;
    @FXML private Button actionContexte;

    public MainController(AuthService authService,
                          SessionManager sessionManager,
                          Runnable onLogout,
                          PageNavigator navigator) {
        this.authService = authService;
        this.sessionManager = sessionManager;
        this.onLogout = onLogout;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        Utilisateur utilisateur = sessionManager.getUtilisateurConnecte();
        if (utilisateur != null) {
            utilisateurLabel.setText(utilisateur.getPrenom() + " " + utilisateur.getNom());
        }
    }

    public void afficher(Page page, Parent contenu) {
        Page rubrique = switch (page) {
            case PRODUITS -> Page.STOCK;
            case APPROVISIONNEMENTS -> Page.FOURNISSEURS;
            case PANIER -> Page.ACCUEIL;
            case VENTES, TICKETS -> Page.BILANS;
            default -> page;
        };
        navigation.getChildren().forEach(bouton ->
            bouton.pseudoClassStateChanged(ACTIF, rubrique.name().equals(bouton.getUserData())));

        actionContexte.setUserData(null);
        switch (page) {
            case VENTES -> proposer("Nouvelle vente", Page.PANIER);
            case BILANS -> proposer("Ouvrir les tickets", Page.TICKETS);
            case TICKETS -> proposer("Choisir une vente", Page.BILANS);
            case ALERTES -> proposer("Seuils par produit", Page.PRODUITS);
            default -> { }
        }
        boolean actionDisponible = actionContexte.getUserData() != null;
        barreContexte.setVisible(actionDisponible);
        barreContexte.setManaged(actionDisponible);
        if (!workspace.getChildren().contains(contenu)) {
            workspace.getChildren().setAll(contenu);
        }
    }

    private void proposer(String libelle, Page destination) {
        actionContexte.setText(libelle);
        actionContexte.setUserData(destination.name());
    }

    @FXML
    private void handleOpenPage(ActionEvent event) {
        if (event.getSource() instanceof Button bouton && bouton.getUserData() instanceof String code) {
            UiFeedback.executer(() -> navigator.open(Page.valueOf(code)), () -> {});
        }
    }

    @FXML
    private void handleDeconnexion() {
        authService.deconnecter();
        onLogout.run();
    }
}
