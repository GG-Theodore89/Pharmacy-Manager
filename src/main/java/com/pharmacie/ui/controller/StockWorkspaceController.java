package com.pharmacie.ui.controller;

import com.pharmacie.ui.Page;
import javafx.fxml.FXML;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;

public class StockWorkspaceController {

    @FXML private TabPane stockTabs;
    @FXML private Tab produitsTab;
    @FXML private Tab lotsTab;
    @FXML private Tab approvisionnementsTab;
    @FXML private ProduitsController produitsController;
    @FXML private StockController lotsController;
    @FXML private ApprovisionnementsController approvisionnementsController;

    @FXML
    private void initialize() {
        produitsController.setConsulterLots(produit -> {
            lotsController.choisirProduit(produit);
            choisir(lotsTab);
        });
        approvisionnementsController.setOuvrirCatalogue(() -> choisir(produitsTab));
        stockTabs.getSelectionModel().selectedItemProperty().addListener(
            (observable, ancienne, selection) -> actualiser(selection));
    }

    public void ouvrir(Page route) {
        switch (route) {
            case PRODUITS -> choisir(produitsTab);
            case APPROVISIONNEMENTS -> {
                approvisionnementsController.ouvrirSaisie();
                choisir(approvisionnementsTab);
            }
            default -> actualiser(stockTabs.getSelectionModel().getSelectedItem());
        }
    }

    private void choisir(Tab onglet) {
        if (stockTabs.getSelectionModel().getSelectedItem() == onglet) {
            actualiser(onglet);
        } else {
            stockTabs.getSelectionModel().select(onglet);
        }
    }

    private void actualiser(Tab onglet) {
        if (onglet == produitsTab) {
            produitsController.actualiser();
        } else if (onglet == lotsTab) {
            lotsController.actualiser();
        } else if (onglet == approvisionnementsTab) {
            approvisionnementsController.actualiser();
        }
    }
}
