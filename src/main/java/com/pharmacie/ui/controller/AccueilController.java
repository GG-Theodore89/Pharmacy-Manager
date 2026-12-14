package com.pharmacie.ui.controller;

import com.pharmacie.dto.Alerte;
import com.pharmacie.dto.Bilan;
import com.pharmacie.model.StatutVente;
import com.pharmacie.model.Vente;
import com.pharmacie.service.AlerteService;
import com.pharmacie.service.BilanService;
import com.pharmacie.service.ProduitService;
import com.pharmacie.service.StockService;
import com.pharmacie.service.TypeAlerte;
import com.pharmacie.service.VenteService;
import com.pharmacie.ui.Page;
import com.pharmacie.ui.PageNavigator;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class AccueilController {

    private static final System.Logger JOURNAL = System.getLogger(AccueilController.class.getName());
    private static final int TAILLE_APERCU = 5;
    private static final double LARGEUR_DISPOSITION_LARGE = 860;
    private static final DateTimeFormatter DATE_JOUR =
        DateTimeFormatter.ofPattern("EEEE d MMMM uuuu", Locale.FRANCE);
    private static final DateTimeFormatter DATE_VENTE =
        DateTimeFormatter.ofPattern("dd/MM/uu HH:mm", Locale.FRANCE);

    private final BilanService bilanService;
    private final VenteService venteService;
    private final ProduitService produitService;
    private final StockService stockService;
    private final AlerteService alerteService;
    private final PageNavigator navigator;
    private final DecimalFormat formatMontant =
        new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.FRANCE));

    @FXML private VBox contenuAccueil;
    @FXML private GridPane indicateurs;
    @FXML private GridPane raccourcis;
    @FXML private GridPane apercus;
    @FXML private Label dateLabel;
    @FXML private Label chiffreAffairesLabel;
    @FXML private Label ventesJourLabel;
    @FXML private Label produitsDisponiblesLabel;
    @FXML private Label alertesActivesLabel;
    @FXML private Label chargementErreurLabel;
    @FXML private TableView<Alerte> alertesTable;
    @FXML private TableColumn<Alerte, String> typeAlerteCol;
    @FXML private TableColumn<Alerte, String> produitAlerteCol;
    @FXML private TableColumn<Alerte, String> detailAlerteCol;
    @FXML private Label alertesPlaceholder;
    @FXML private TableView<Vente> ventesTable;
    @FXML private TableColumn<Vente, String> numeroVenteCol;
    @FXML private TableColumn<Vente, String> dateVenteCol;
    @FXML private TableColumn<Vente, String> montantVenteCol;
    @FXML private TableColumn<Vente, String> statutVenteCol;
    @FXML private Label ventesPlaceholder;

    public AccueilController(BilanService bilanService,
                             VenteService venteService,
                             ProduitService produitService,
                             StockService stockService,
                             AlerteService alerteService,
                             PageNavigator navigator) {
        this.bilanService = bilanService;
        this.venteService = venteService;
        this.produitService = produitService;
        this.stockService = stockService;
        this.alerteService = alerteService;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        alertesTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        typeAlerteCol.setCellValueFactory(cellule ->
            new ReadOnlyStringWrapper(libelleAlerte(cellule.getValue().getTypeAlert())));
        produitAlerteCol.setCellValueFactory(cellule ->
            new ReadOnlyStringWrapper(cellule.getValue().getProduit().getNom()));
        detailAlerteCol.setCellValueFactory(cellule -> {
            Alerte alerte = cellule.getValue();
            String detail = alerte.getLot() == null
                ? alerte.getQuantite() + " en stock"
                : "Lot " + alerte.getLot().getNumeroLot();
            return new ReadOnlyStringWrapper(detail);
        });

        ventesTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        numeroVenteCol.setCellValueFactory(cellule ->
            new ReadOnlyStringWrapper(String.valueOf(cellule.getValue().getId())));
        dateVenteCol.setCellValueFactory(cellule ->
            new ReadOnlyStringWrapper(DATE_VENTE.format(cellule.getValue().getDateVente())));
        montantVenteCol.setCellValueFactory(cellule ->
            new ReadOnlyStringWrapper(montant(cellule.getValue().getMontantTotal())));
        statutVenteCol.setCellValueFactory(cellule -> new ReadOnlyStringWrapper(
            cellule.getValue().getStatut() == StatutVente.ANNULEE ? "Annulée" : "Validée"));

        chargementErreurLabel.managedProperty().bind(chargementErreurLabel.visibleProperty());
        disposer(false);
        contenuAccueil.widthProperty().addListener((observable, ancienneLargeur, nouvelleLargeur) -> {
            boolean large = nouvelleLargeur.doubleValue() >= LARGEUR_DISPOSITION_LARGE;
            if (large != (ancienneLargeur.doubleValue() >= LARGEUR_DISPOSITION_LARGE)) {
                disposer(large);
            }
        });
    }

    @FXML
    public void actualiser() {
        LocalDate aujourdhui = LocalDate.now();
        dateLabel.setText(DATE_JOUR.format(aujourdhui));
        chiffreAffairesLabel.setText("—");
        ventesJourLabel.setText("—");
        produitsDisponiblesLabel.setText("—");
        alertesActivesLabel.setText("—");
        alertesTable.getItems().clear();
        ventesTable.getItems().clear();
        alertesPlaceholder.setText("Alertes indisponibles.");
        ventesPlaceholder.setText("Ventes indisponibles.");

        List<String> echecs = new ArrayList<>();
        charger(echecs, "bilan du jour", () -> {
            Bilan bilan = bilanService.genererBilan(aujourdhui, aujourdhui);
            chiffreAffairesLabel.setText(montant(bilan.getChiffreAffaires()));
            ventesJourLabel.setText(String.valueOf(bilan.getNombreVentes()));
        });
        charger(echecs, "stock disponible", () -> {
            long produitsDisponibles = produitService.rechercher("").stream()
                .filter(produit -> stockService.verifierDisponibilite(produit.getId(), 1))
                .count();
            produitsDisponiblesLabel.setText(String.valueOf(produitsDisponibles));
        });
        charger(echecs, "alertes", () -> {
            List<Alerte> alertes = alerteService.toutesLesAlertes();
            alertesActivesLabel.setText(String.valueOf(alertes.size()));
            alertesTable.getItems().setAll(alertes.stream()
                .sorted(Comparator.comparingInt(alerte -> priorite(alerte.getTypeAlert())))
                .limit(TAILLE_APERCU).toList());
            alertesPlaceholder.setText("Aucune alerte active.");
        });
        charger(echecs, "dernières ventes", () -> {
            ventesTable.getItems().setAll(venteService.rechercherVentes(null, null, null, null).stream()
                .sorted(Comparator.comparing(Vente::getDateVente)
                    .thenComparingInt(Vente::getId).reversed())
                .limit(TAILLE_APERCU).toList());
            ventesPlaceholder.setText("Aucune vente enregistrée.");
        });

        chargementErreurLabel.setText(echecs.isEmpty() ? ""
            : "Données indisponibles pour le moment · " + String.join(", ", echecs));
        chargementErreurLabel.setVisible(!echecs.isEmpty());
    }

    private void charger(List<String> echecs, String source, Runnable lecture) {
        try {
            lecture.run();
        } catch (RuntimeException exception) {
            echecs.add(source);
            JOURNAL.log(System.Logger.Level.WARNING, "Impossible de charger " + source, exception);
        }
    }

    @FXML
    private void handleNavigation(ActionEvent event) {
        if (event.getSource() instanceof Button bouton && bouton.getUserData() instanceof String code) {
            UiFeedback.executer(() -> navigator.open(Page.valueOf(code)), () -> {});
        }
    }

    private String montant(BigDecimal valeur) {
        return formatMontant.format(valeur) + " DH";
    }

    private static int priorite(TypeAlerte type) {
        return switch (type) {
            case PERIME -> 0;
            case RUPTURE -> 1;
            case PEREMPTION_PROCHE -> 2;
            case STOCK_BAS -> 3;
        };
    }

    private static String libelleAlerte(TypeAlerte type) {
        return switch (type) {
            case PERIME -> "Périmé";
            case RUPTURE -> "Rupture";
            case PEREMPTION_PROCHE -> "Péremption proche";
            case STOCK_BAS -> "Stock bas";
        };
    }

    private void disposer(boolean large) {
        disposer(indicateurs, large ? 4 : 2);
        disposer(raccourcis, large ? 4 : 2);
        disposer(apercus, large ? 2 : 1);
    }

    private void disposer(GridPane grille, int colonnes) {
        grille.getColumnConstraints().clear();
        for (int colonne = 0; colonne < colonnes; colonne++) {
            ColumnConstraints largeur = new ColumnConstraints();
            largeur.setPercentWidth(100.0 / colonnes);
            grille.getColumnConstraints().add(largeur);
        }
        for (int index = 0; index < grille.getChildren().size(); index++) {
            GridPane.setConstraints(grille.getChildren().get(index), index % colonnes, index / colonnes);
        }
    }
}
