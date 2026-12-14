package com.pharmacie.ui.controller;

import com.pharmacie.config.AppConfig;
import com.pharmacie.dto.Alerte;
import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.model.Produit;
import com.pharmacie.service.AlerteService;
import com.pharmacie.service.ProduitService;
import com.pharmacie.service.TypeAlerte;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Locale;

public class AlertesController {

    private static final String TOUTES = "TOUTES";

    private final AlerteService alerteService;
    private final ProduitService produitService;

    @FXML private ComboBox<String> typeComboBox;
    @FXML private TableView<Alerte> alertesTable;
    @FXML private TableColumn<Alerte, TypeAlerte> typeCol;
    @FXML private TableColumn<Alerte, String> produitCol;
    @FXML private TableColumn<Alerte, Integer> quantiteCol;
    @FXML private TableColumn<Alerte, String> lotCol;
    @FXML private TableColumn<Alerte, LocalDate> dateCol;
    @FXML private TableColumn<Alerte, String> messageCol;
    @FXML private Label countLabel;
    @FXML private Label detailAlerteLabel;
    @FXML private TextField joursField;
    @FXML private Label joursMessageLabel;
    @FXML private TextField rechercheProduitField;
    @FXML private ComboBox<Produit> produitsCombo;
    @FXML private Label seuilActuelLabel;
    @FXML private TextField seuilField;
    @FXML private Label seuilMessageLabel;
    @FXML private Button enregistrerSeuilButton;

    public AlertesController(AlerteService alerteService, ProduitService produitService) {
        this.alerteService = alerteService;
        this.produitService = produitService;
    }

    @FXML
    private void initialize() {
        typeCol.setCellValueFactory(cellule -> new ReadOnlyObjectWrapper<>(cellule.getValue().getTypeAlert()));
        produitCol.setCellValueFactory(cellule -> new ReadOnlyObjectWrapper<>(cellule.getValue().getProduit().getNom()));
        quantiteCol.setCellValueFactory(cellule -> new ReadOnlyObjectWrapper<>(cellule.getValue().getQuantite()));
        lotCol.setCellValueFactory(cellule -> new ReadOnlyObjectWrapper<>(
            cellule.getValue().getLot() == null ? "—" : cellule.getValue().getLot().getNumeroLot()));
        dateCol.setCellValueFactory(cellule -> new ReadOnlyObjectWrapper<>(
            cellule.getValue().getLot() == null ? null : cellule.getValue().getLot().getDatePeremption()));
        messageCol.setCellValueFactory(cellule -> new ReadOnlyObjectWrapper<>(cellule.getValue().getMessage()));
        CellulesStock.texteComplet(produitCol);
        CellulesStock.texteComplet(lotCol);
        CellulesStock.texteComplet(messageCol);
        typeCol.setCellFactory(colonne -> new TableCell<>() {
            private final Label pastille = new Label();

            @Override
            protected void updateItem(TypeAlerte type, boolean vide) {
                super.updateItem(type, vide);
                if (vide || type == null) {
                    setGraphic(null);
                } else {
                    pastille.setText(AccueilController.libelleAlerte(type));
                    pastille.getStyleClass().setAll("lot-badge", switch (type) {
                        case PERIME, RUPTURE -> "lot-perime";
                        case PEREMPTION_PROCHE, STOCK_BAS -> "lot-proche";
                    });
                    setGraphic(pastille);
                }
            }
        });
        alertesTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        alertesTable.getSelectionModel().selectedItemProperty().addListener((observable, ancienne, alerte) ->
            detailAlerteLabel.setText(alerte == null ? "" : alerte.getMessage()));

        typeComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(String type) {
                return type == null || TOUTES.equals(type) ? "Tous les types"
                    : AccueilController.libelleAlerte(TypeAlerte.valueOf(type));
            }

            @Override
            public String fromString(String texte) {
                throw new UnsupportedOperationException();
            }
        });
        typeComboBox.getItems().add(TOUTES);
        for (TypeAlerte type : TypeAlerte.values()) {
            typeComboBox.getItems().add(type.name());
        }
        typeComboBox.setValue(TOUTES);
        joursField.setText(String.valueOf(AppConfig.getjoursAlertePeremption()));

        produitsCombo.setConverter(StockController.selecteurProduit());
        var sansProduit = produitsCombo.valueProperty().isNull();
        enregistrerSeuilButton.disableProperty().bind(sansProduit);
        seuilField.disableProperty().bind(sansProduit);
        produitsCombo.valueProperty().addListener((observable, ancien, produit) -> afficherSeuil(produit));
    }

    @FXML
    public void actualiser() {
        UiFeedback.executer(() -> {
            String selection = typeComboBox.getValue();
            var alertes = selection == null || TOUTES.equals(selection)
                ? alerteService.toutesLesAlertes() : alerteService.consulter(TypeAlerte.valueOf(selection));
            alertesTable.getSelectionModel().clearSelection();
            alertesTable.getItems().setAll(alertes);
            alertesTable.sort();
            countLabel.setText(alertes.size() + (alertes.size() == 1 ? " alerte" : " alertes"));
        }, () -> {});
    }

    @FXML
    private void handleToutes() {
        typeComboBox.setValue(TOUTES);
        actualiser();
    }

    @FXML
    private void handleEnregistrerJours() {
        UiFeedback.executer(() -> {
            int jours = UiFeedback.entier(joursField, "Le nombre de jours");
            try {
                AppConfig.setjoursAlertePeremption(jours);
            } catch (IllegalArgumentException exception) {
                throw new DonneeInvalideException("Le nombre de jours doit être strictement positif.");
            }
            joursField.setText(String.valueOf(AppConfig.getjoursAlertePeremption()));
            joursMessageLabel.setText("Délai de péremption actualisé.");
        }, this::actualiser);
    }

    @FXML
    private void handleRechercherProduit() {
        UiFeedback.executer(this::chargerProduits, () -> {});
    }

    private void chargerProduits() {
        String texte = UiFeedback.texte(rechercheProduitField);
        String filtre = texte.toLowerCase(Locale.ROOT);
        var produits = new ArrayList<>(produitService.rechercher(texte));
        produitService.listerDesactives().stream()
            .filter(produit -> produit.getNom().toLowerCase(Locale.ROOT).contains(filtre))
            .forEach(produits::add);
        Produit ancien = produitsCombo.getValue();
        Produit selection = ancien == null ? null : produits.stream()
            .filter(produit -> produit.getId() == ancien.getId()).findFirst().orElse(null);
        produitsCombo.getItems().setAll(produits);
        produitsCombo.setValue(selection != null ? selection : produits.isEmpty() ? null : produits.getFirst());
    }

    @FXML
    private void handleEnregistrerSeuil() {
        Produit produit = produitsCombo.getValue();
        if (produit == null) {
            return;
        }
        UiFeedback.executer(() -> {
            int seuil = UiFeedback.entier(seuilField, "Le seuil");
            produitService.definirSeuil(produit.getId(), seuil);
            produit.setSeuilAlerte(seuil);
            afficherSeuil(produit);
            seuilMessageLabel.setText("Seuil enregistré pour " + produit.getNom() + ".");
        }, this::actualiser);
    }

    private void afficherSeuil(Produit produit) {
        seuilMessageLabel.setText("");
        String seuil = produit == null ? "" : String.valueOf(produit.getSeuilAlerte());
        seuilActuelLabel.setText(produit == null ? "—" : seuil);
        seuilField.setText(seuil);
    }
}
