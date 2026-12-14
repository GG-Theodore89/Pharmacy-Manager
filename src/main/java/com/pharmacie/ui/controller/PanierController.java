package com.pharmacie.ui.controller;

import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.exception.VenteValideeSansTicketException;
import com.pharmacie.model.Client;
import com.pharmacie.model.LignePanier;
import com.pharmacie.model.Panier;
import com.pharmacie.model.Produit;
import com.pharmacie.model.Utilisateur;
import com.pharmacie.model.Vente;
import com.pharmacie.security.SessionManager;
import com.pharmacie.service.ClientService;
import com.pharmacie.service.ProduitService;
import com.pharmacie.service.StockService;
import com.pharmacie.service.TicketService;
import com.pharmacie.service.VenteService;
import com.pharmacie.ui.AppState;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public class PanierController {

    private final AppState appState;
    private final Panier panier;
    private final ProduitService produitService;
    private final StockService stockService;
    private final ClientService clientService;
    private final VenteService venteService;
    private final TicketService ticketService;
    private final SessionManager sessionManager;
    private final DecimalFormat formatMontant =
        new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.FRANCE));

    private Client clientAssocie;
    private boolean validationEnCours;

    @FXML private TextField rechercheField;
    @FXML private TableView<ProduitDisponible> catalogueTable;
    @FXML private TableColumn<ProduitDisponible, String> nomCatalogueCol;
    @FXML private TableColumn<ProduitDisponible, String> prixCatalogueCol;
    @FXML private TableColumn<ProduitDisponible, Integer> stockCatalogueCol;
    @FXML private TextField quantiteField;
    @FXML private Button ajouterButton;
    @FXML private Label catalogueMessageLabel;

    @FXML private TableView<LignePanier> panierTable;
    @FXML private TableColumn<LignePanier, String> produitCol;
    @FXML private TableColumn<LignePanier, Integer> quantiteCol;
    @FXML private TableColumn<LignePanier, String> prixCol;
    @FXML private TableColumn<LignePanier, String> sousTotalCol;
    @FXML private TextField nouvelleQuantiteField;
    @FXML private Button modifierButton;
    @FXML private Button retirerButton;
    @FXML private Button viderButton;
    @FXML private Label totalLabel;

    @FXML private Label clientLabel;
    @FXML private Button retirerClientButton;
    @FXML private Button validerButton;
    @FXML private Button ticketButton;
    @FXML private Label resultatLabel;

    public PanierController(AppState appState, ProduitService produitService, StockService stockService,
                            ClientService clientService, VenteService venteService, TicketService ticketService,
                            SessionManager sessionManager) {
        this.appState = appState;
        this.panier = appState.getPanier();
        this.produitService = produitService;
        this.stockService = stockService;
        this.clientService = clientService;
        this.venteService = venteService;
        this.ticketService = ticketService;
        this.sessionManager = sessionManager;
        formatMontant.setMaximumFractionDigits(340);
    }

    @FXML
    private void initialize() {
        catalogueTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        nomCatalogueCol.setCellValueFactory(cellule ->
            new ReadOnlyObjectWrapper<>(cellule.getValue().produit().getNom()));
        afficherNomComplet(nomCatalogueCol);
        prixCatalogueCol.setCellValueFactory(cellule ->
            new ReadOnlyObjectWrapper<>(montant(cellule.getValue().produit().getPrixVente())));
        stockCatalogueCol.setCellValueFactory(cellule -> new ReadOnlyObjectWrapper<>(cellule.getValue().stock()));
        ajouterButton.disableProperty().bind(catalogueTable.getSelectionModel().selectedItemProperty().isNull());

        panierTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        produitCol.setCellValueFactory(cellule -> new ReadOnlyObjectWrapper<>(cellule.getValue().getNom()));
        afficherNomComplet(produitCol);
        quantiteCol.setCellValueFactory(cellule -> new ReadOnlyObjectWrapper<>(cellule.getValue().getQuantite()));
        prixCol.setCellValueFactory(cellule ->
            new ReadOnlyObjectWrapper<>(montant(cellule.getValue().getPrixUnitaire())));
        sousTotalCol.setCellValueFactory(cellule ->
            new ReadOnlyObjectWrapper<>(montant(cellule.getValue().getSousTotal())));

        var selection = panierTable.getSelectionModel().selectedItemProperty();
        modifierButton.disableProperty().bind(selection.isNull());
        retirerButton.disableProperty().bind(selection.isNull());
        nouvelleQuantiteField.disableProperty().bind(selection.isNull());
        selection.addListener((observable, ancienne, ligne) ->
            nouvelleQuantiteField.setText(ligne == null ? "" : String.valueOf(ligne.getQuantite())));
        catalogueMessageLabel.managedProperty().bind(catalogueMessageLabel.textProperty().isNotEmpty());
        resultatLabel.managedProperty().bind(resultatLabel.textProperty().isNotEmpty());
        ticketButton.managedProperty().bind(ticketButton.visibleProperty());
        afficherClient();
    }

    public void actualiser() {
        afficherPanier(panierTable.getSelectionModel().getSelectedItem());
        actualiserCatalogue();
    }

    @FXML
    private void actualiserCatalogue() {
        ProduitDisponible selection = catalogueTable.getSelectionModel().getSelectedItem();
        try {
            var resultats = produitService.rechercher(UiFeedback.texte(rechercheField)).stream()
                .map(produit -> new ProduitDisponible(produit, stockService.calculerStock(produit.getId())))
                .toList();
            catalogueTable.getSelectionModel().clearSelection();
            catalogueTable.getItems().setAll(resultats);
            if (selection != null) {
                resultats.stream().filter(ligne -> ligne.produit().getId() == selection.produit().getId())
                    .findFirst().ifPresent(catalogueTable.getSelectionModel()::select);
            }
            catalogueMessageLabel.setText("");
        } catch (RuntimeException exception) {
            catalogueTable.getItems().clear();
            catalogueMessageLabel.setText("Catalogue indisponible. Relancez la recherche.");
            System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING,
                "Impossible de charger le catalogue de vente.", exception);
        }
    }

    @FXML
    private void handleAjouter() {
        ProduitDisponible selection = catalogueTable.getSelectionModel().getSelectedItem();
        if (selection == null) {
            return;
        }
        UiFeedback.executer(() -> {
            Produit produit = selection.produit();
            int quantite = quantitePositive(quantiteField);
            LignePanier ligne = panier.getLignes().stream()
                .filter(l -> l.getProduitId() == produit.getId()).findFirst().orElse(null);
            long demande = ligne == null ? quantite : (long) ligne.getQuantite() + quantite;
            verifierStock(produit.getId(), produit.getNom(), demande);
            if (ligne == null) {
                ligne = new LignePanier(produit.getId(), produit.getNom(), quantite, produit.getPrixVente());
                panier.ajouterProduit(ligne);
            } else {
                // L'ajout conserve le prix unitaire déjà affiché sur cette ligne du panier.
                panier.modifierQuantite(produit.getId(), (int) demande);
            }
            afficherPanier(ligne);
        }, () -> {});
    }

    @FXML
    private void handleModifierQuantite() {
        LignePanier ligne = panierTable.getSelectionModel().getSelectedItem();
        if (ligne == null) {
            return;
        }
        UiFeedback.executer(() -> {
            int quantite = quantitePositive(nouvelleQuantiteField);
            verifierStock(ligne.getProduitId(), ligne.getNom(), quantite);
            panier.modifierQuantite(ligne.getProduitId(), quantite);
            afficherPanier(ligne);
        }, () -> {});
    }

    @FXML
    private void handleRetirer() {
        LignePanier ligne = panierTable.getSelectionModel().getSelectedItem();
        if (ligne != null) {
            panier.supprimerProduit(ligne.getProduitId());
            afficherPanier(null);
        }
    }

    @FXML
    private void handleVider() {
        panier.vider();
        afficherPanier(null);
    }

    @FXML
    private void handleAssocierClient() {
        var dialogue = new SelectionClientDialog(clientLabel.getScene().getWindow(), clientService, clientAssocie);
        dialogue.showAndWait().ifPresent(client -> {
            clientAssocie = client;
            afficherClient();
        });
    }

    @FXML
    private void handleRetirerClient() {
        clientAssocie = null;
        afficherClient();
    }

    @FXML
    private void handleValiderVente() {
        if (validationEnCours || panier.getLignes().isEmpty()) {
            return;
        }
        Utilisateur utilisateur = sessionManager.getUtilisateurConnecte();
        if (utilisateur == null) {
            UiFeedback.erreur(new DonneeInvalideException("Connectez-vous avant de valider une vente."));
            return;
        }

        validationEnCours = true;
        validerButton.setDisable(true);
        resultatLabel.setText("");
        try {
            Vente vente;
            String avisTicket = null;
            try {
                vente = venteService.validerVente(panier, utilisateur.getId(), identifiantClient());
            } catch (VenteValideeSansTicketException exception) {
                vente = exception.getVente();
                avisTicket = exception.getMessage();
            } catch (RuntimeException exception) {
                actualiserCatalogue();
                UiFeedback.erreur(exception);
                return;
            }

            appState.setDerniereVente(vente);
            appState.setVenteSelectionnee(vente);
            panier.vider();
            handleRetirerClient();
            afficherPanier(null);
            resultatLabel.setText(avisTicket == null ? "Vente n° " + vente.getId() + " validée." : avisTicket);
            actualiserCatalogue();
        } finally {
            validationEnCours = false;
            validerButton.setDisable(panier.getLignes().isEmpty());
        }
    }

    @FXML
    private void handleGenererTicket() {
        Vente vente = appState.getDerniereVente();
        if (vente != null) {
            UiFeedback.executer(() -> ticketService.reimprimerTicket(vente.getId()),
                () -> resultatLabel.setText("Ticket de la vente n° " + vente.getId() + " affiché."));
        }
    }

    private Integer identifiantClient() {
        if (clientAssocie == null) {
            return null;
        }
        Integer id = clientAssocie.getId();
        return SelectionClientDialog.rechercherClients(clientService, "").stream()
            .filter(SelectionClientDialog::eligible)
            .filter(client -> id.equals(client.getId()))
            .map(Client::getId).findFirst()
            .orElseThrow(() -> new DonneeInvalideException(
                "Le client associé n’est plus disponible. Choisissez un autre client ou retirez l’association."));
    }

    private void afficherClient() {
        clientLabel.setText(clientAssocie == null ? "Vente anonyme"
            : clientAssocie.getPrenom() + " " + clientAssocie.getNom() + " — n° " + clientAssocie.getId());
        retirerClientButton.setDisable(clientAssocie == null);
    }

    private void afficherPanier(LignePanier selection) {
        panierTable.getSelectionModel().clearSelection();
        panierTable.getItems().setAll(panier.getLignes());
        if (selection != null) {
            panierTable.getSelectionModel().select(selection);
            panierTable.scrollTo(selection);
        }
        totalLabel.setText(montant(panier.calculerTotal()));
        boolean vide = panier.getLignes().isEmpty();
        viderButton.setDisable(vide);
        validerButton.setDisable(vide || validationEnCours);
        ticketButton.setVisible(appState.getDerniereVente() != null);
    }

    private int quantitePositive(TextField champ) {
        int quantite = UiFeedback.entier(champ, "La quantité");
        if (quantite <= 0) {
            throw new DonneeInvalideException("La quantité doit être strictement positive.");
        }
        return quantite;
    }

    private void verifierStock(int produitId, String nom, long quantite) {
        if (quantite > Integer.MAX_VALUE || !stockService.verifierDisponibilite(produitId, (int) quantite)) {
            throw new DonneeInvalideException("Stock insuffisant pour le produit : " + nom);
        }
    }

    private String montant(BigDecimal valeur) {
        return formatMontant.format(valeur) + " DH";
    }

    private static <T> void afficherNomComplet(TableColumn<T, String> colonne) {
        colonne.setCellFactory(ignored -> new TableCell<>() {
            private final Tooltip nomComplet = new Tooltip();

            @Override
            protected void updateItem(String nom, boolean vide) {
                super.updateItem(nom, vide);
                setText(vide ? null : nom);
                nomComplet.setText(nom);
                setTooltip(vide || nom == null ? null : nomComplet);
            }
        });
    }

    private record ProduitDisponible(Produit produit, int stock) {
    }
}
