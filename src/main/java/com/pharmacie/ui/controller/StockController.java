package com.pharmacie.ui.controller;

import com.pharmacie.model.Lot;
import com.pharmacie.model.Produit;
import com.pharmacie.service.AlerteService;
import com.pharmacie.service.ProduitService;
import com.pharmacie.service.StockService;
import com.pharmacie.service.TypeAlerte;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class StockController {

    private final StockService stockService;
    private final ProduitService produitService;
    private final AlerteService alerteService;
    private List<LigneLot> lots = List.of();
    private boolean actualisationProduits;

    @FXML private TextField rechercheLotsField;
    @FXML private ComboBox<Produit> produitLotsCombo;
    @FXML private ComboBox<EtatLot> filtreLotsCombo;
    @FXML private TextField quantiteField;
    @FXML private Label stockLabel;
    @FXML private Label disponibiliteLabel;
    @FXML private TableView<LigneLot> lotsTable;
    @FXML private TableColumn<LigneLot, String> produitCol;
    @FXML private TableColumn<LigneLot, String> numeroLotCol;
    @FXML private TableColumn<LigneLot, Integer> receptionCol;
    @FXML private TableColumn<LigneLot, LocalDate> peremptionCol;
    @FXML private TableColumn<LigneLot, Integer> initialeCol;
    @FXML private TableColumn<LigneLot, Integer> disponibleCol;
    @FXML private TableColumn<LigneLot, EtatLot> etatLotCol;

    public StockController(StockService stockService, ProduitService produitService, AlerteService alerteService) {
        this.stockService = stockService;
        this.produitService = produitService;
        this.alerteService = alerteService;
    }

    @FXML
    private void initialize() {
        produitLotsCombo.setConverter(selecteurProduit());
        filtreLotsCombo.getItems().setAll(EtatLot.values());
        filtreLotsCombo.setValue(EtatLot.TOUS);
        produitCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().produit().getNom()));
        numeroLotCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().lot().getNumeroLot()));
        CellulesStock.texteComplet(produitCol);
        CellulesStock.texteComplet(numeroLotCol);
        receptionCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().lot().getApprovisionnementId()));
        peremptionCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().lot().getDatePeremption()));
        initialeCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().lot().getQuantiteInitiale()));
        disponibleCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().lot().getQuantiteDisponible()));
        etatLotCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().etat()));
        etatLotCol.setCellFactory(colonne -> new TableCell<>() {
            private final Label pastille = new Label();

            @Override
            protected void updateItem(EtatLot etat, boolean vide) {
                super.updateItem(etat, vide);
                if (vide || etat == null) {
                    setGraphic(null);
                } else {
                    pastille.setText(etat.toString());
                    pastille.getStyleClass().setAll("lot-badge", "lot-" + etat.name().toLowerCase(Locale.ROOT));
                    setGraphic(pastille);
                }
            }
        });
        lotsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
    }

    public void choisirProduit(Produit produit) {
        actualisationProduits = true;
        try {
            rechercheLotsField.clear();
            produitLotsCombo.setValue(produit);
        } finally {
            actualisationProduits = false;
        }
    }

    @FXML
    public void actualiser() {
        UiFeedback.executer(() -> {
            Produit selection = produitLotsCombo.getValue();
            String recherche = UiFeedback.texte(rechercheLotsField);
            var produits = new ArrayList<>(produitService.rechercher(recherche));
            String filtre = recherche.toLowerCase(Locale.ROOT);
            produitService.listerDesactives().stream()
                .filter(produit -> produit.getNom().toLowerCase(Locale.ROOT).contains(filtre))
                .forEach(produits::add);
            Produit nouveau = selection == null ? null : produits.stream()
                .filter(produit -> produit.getId() == selection.getId()).findFirst().orElse(null);
            if (nouveau == null && !produits.isEmpty()) {
                nouveau = produits.getFirst();
            }
            actualisationProduits = true;
            try {
                produitLotsCombo.getItems().setAll(produits);
                produitLotsCombo.setValue(nouveau);
            } finally {
                actualisationProduits = false;
            }
            chargerLots();
        }, () -> {});
    }

    @FXML
    private void handleChoisirProduit() {
        if (!actualisationProduits) {
            UiFeedback.executer(this::chargerLots, () -> {});
        }
    }

    private void chargerLots() {
        Produit produit = produitLotsCombo.getValue();
        disponibiliteLabel.setText("");
        lots = List.of();
        stockLabel.setText("—");
        handleFiltrerLots();
        if (produit == null) {
            return;
        }
        int stock = stockService.calculerStock(produit.getId());
        var idsProches = alerteService.consulter(TypeAlerte.PEREMPTION_PROCHE).stream()
            .map(alerte -> alerte.getLot().getId()).collect(Collectors.toSet());
        LocalDate aujourdHui = LocalDate.now();
        lots = stockService.lotsDuProduit(produit.getId()).stream()
            .map(lot -> new LigneLot(produit, lot, etat(lot, aujourdHui, idsProches.contains(lot.getId()))))
            .toList();
        stockLabel.setText(String.valueOf(stock));
        handleFiltrerLots();
    }

    private EtatLot etat(Lot lot, LocalDate aujourdHui, boolean proche) {
        if (lot.estPerime(aujourdHui)) {
            return EtatLot.PERIME;
        }
        if (proche) {
            return EtatLot.PROCHE;
        }
        return lot.getQuantiteDisponible() == 0 ? EtatLot.EPUISE : EtatLot.VALIDE;
    }

    @FXML
    private void handleFiltrerLots() {
        EtatLot filtre = filtreLotsCombo.getValue();
        lotsTable.getItems().setAll(lots.stream()
            .filter(ligne -> filtre == null || filtre == EtatLot.TOUS || filtre == ligne.etat())
            .toList());
        lotsTable.sort();
    }

    @FXML
    private void handleVerifierDisponibilite() {
        Produit produit = produitLotsCombo.getValue();
        if (produit == null) {
            return;
        }
        UiFeedback.executer(() -> {
            int quantite = UiFeedback.entier(quantiteField, "La quantité");
            disponibiliteLabel.setText(stockService.verifierDisponibilite(produit.getId(), quantite)
                ? "Disponible" : "Insuffisant");
        }, () -> {});
    }

    static StringConverter<Produit> selecteurProduit() {
        return new StringConverter<>() {
            @Override
            public String toString(Produit produit) {
                if (produit == null) {
                    return "";
                }
                return produit.getNom() + (produit.isActif() ? "" : " (inactif)");
            }

            @Override
            public Produit fromString(String texte) {
                throw new UnsupportedOperationException();
            }
        };
    }

    private record LigneLot(Produit produit, Lot lot, EtatLot etat) {
    }

    private enum EtatLot {
        TOUS("Tous les états"), PERIME("Périmé"), PROCHE("Péremption proche"), VALIDE("Valide"), EPUISE("Épuisé");

        private final String libelle;

        EtatLot(String libelle) {
            this.libelle = libelle;
        }

        @Override
        public String toString() {
            return libelle;
        }
    }
}
