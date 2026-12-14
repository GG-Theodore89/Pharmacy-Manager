package com.pharmacie.ui.controller;

import com.pharmacie.dto.Bilan;
import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.model.Vente;
import com.pharmacie.service.BilanService;
import com.pharmacie.service.ClientService;
import com.pharmacie.service.VenteService;
import com.pharmacie.ui.AppState;
import com.pharmacie.ui.Page;
import com.pharmacie.ui.PageNavigator;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

public class BilansController {

    private final BilanService bilanService;
    private final VenteService venteService;
    private final ClientService clientService;
    private final AppState appState;
    private final PageNavigator navigator;
    private final Map<Integer, String> nomsClients = new HashMap<>();

    @FXML private DatePicker debutPicker;
    @FXML private DatePicker finPicker;
    @FXML private TextField venteIdField;
    @FXML private TextField clientRechercheField;
    @FXML private TableView<Vente> historiqueTable;
    @FXML private TableColumn<Vente, Integer> referenceCol;
    @FXML private TableColumn<Vente, String> dateCol;
    @FXML private TableColumn<Vente, String> clientCol;
    @FXML private TableColumn<Vente, String> montantCol;
    @FXML private TableColumn<Vente, String> statutCol;
    @FXML private Button annulerButton;
    @FXML private Button ticketButton;
    @FXML private Label messageLabel;
    @FXML private Label detailLabel;
    @FXML private ListView<String> lignesList;
    @FXML private Label caLabel;
    @FXML private Label nombreVentesLabel;
    @FXML private Label annulationsLabel;
    @FXML private Label panierMoyenLabel;

    public BilansController(BilanService bilanService, VenteService venteService, ClientService clientService,
                            AppState appState, PageNavigator navigator) {
        this.bilanService = bilanService;
        this.venteService = venteService;
        this.clientService = clientService;
        this.appState = appState;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        debutPicker.setValue(LocalDate.now().withDayOfMonth(1));
        finPicker.setValue(LocalDate.now());
        referenceCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().getId()));
        dateCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(AffichageVente.date(ligne.getValue().getDateVente())));
        clientCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(nomClient(ligne.getValue())));
        montantCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(AffichageVente.montant(ligne.getValue().getMontantTotal())));
        statutCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(AffichageVente.statut(ligne.getValue())));
        CellulesStock.texteComplet(clientCol);
        historiqueTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        var selectionVide = historiqueTable.getSelectionModel().selectedItemProperty().isNull();
        annulerButton.disableProperty().bind(selectionVide);
        ticketButton.disableProperty().bind(selectionVide);
        historiqueTable.getSelectionModel().selectedItemProperty().addListener((observable, ancienne, vente) -> {
            detailLabel.setText("Sélectionnez une vente.");
            lignesList.getItems().clear();
            if (vente != null) {
                appState.setVenteSelectionnee(vente);
                UiFeedback.executer(() -> afficherDetail(bilanService.detailVente(vente.getId())), () -> {});
            }
        });
    }

    @FXML
    public void actualiser() {
        UiFeedback.executer(() -> {
            LocalDate debut = debutPicker.getValue();
            LocalDate fin = finPicker.getValue();
            if (debut != null && fin != null && debut.isAfter(fin)) {
                throw new DonneeInvalideException("La date de début doit précéder la date de fin.");
            }
            Integer id = UiFeedback.entierOptionnel(venteIdField);
            if (id != null && id <= 0) {
                throw new DonneeInvalideException("La référence doit être un entier positif.");
            }
            String nom = UiFeedback.texte(clientRechercheField);
            var ventes = venteService.rechercherVentes(id, nom, debut, fin);
            nomsClients.clear();
            var clients = clientService.rechercher("");
            if (clients != null) {
                clients.forEach(client -> nomsClients.put(client.getId(), client.getPrenom() + " " + client.getNom()));
            }
            Vente selection = appState.getVenteSelectionnee();
            historiqueTable.getSelectionModel().clearSelection();
            historiqueTable.getItems().setAll(ventes);
            if (selection != null) {
                ventes.stream().filter(vente -> vente.getId() == selection.getId()).findFirst()
                    .ifPresent(historiqueTable.getSelectionModel()::select);
            }
            messageLabel.setText(ventes.size() + " vente(s) affichée(s).");
        }, () -> {});
    }

    @FXML
    private void handleToutAfficher() {
        venteIdField.clear();
        clientRechercheField.clear();
        debutPicker.setValue(null);
        finPicker.setValue(null);
        actualiser();
    }

    @FXML
    private void handleGenererBilan() {
        UiFeedback.executer(() -> afficherBilan(bilanService.genererBilan(
            UiFeedback.date(debutPicker, "La date de début"), UiFeedback.date(finPicker, "La date de fin"))),
            () -> messageLabel.setText("Bilan calculé pour la période indiquée."));
    }

    @FXML
    private void handleOuvrirTickets() {
        navigator.open(Page.TICKETS);
    }

    @FXML
    private void handleOuvrirAnnulation() {
        navigator.open(Page.VENTES);
    }

    private String nomClient(Vente vente) {
        Integer clientId = vente.getClientId();
        return clientId == null ? "Vente anonyme"
            : nomsClients.getOrDefault(clientId, "Client n° " + clientId);
    }

    private void afficherDetail(Vente vente) {
        detailLabel.setText("Vente n° " + vente.getId() + " · " + nomClient(vente)
            + " · " + AffichageVente.statut(vente)
            + (vente.getMotifAnnulation() == null ? "" : "\nMotif d’annulation : " + vente.getMotifAnnulation()));
        lignesList.getItems().setAll(vente.getLignes().stream().map(ligne ->
            (ligne.getNomProduit() == null ? "Produit n° " + ligne.getProduitId() : ligne.getNomProduit())
                + " × " + ligne.getQuantite() + " · " + AffichageVente.montant(ligne.getPrixUnitaire()) + " / unité"
        ).toList());
    }

    private void afficherBilan(Bilan bilan) {
        caLabel.setText(AffichageVente.montant(bilan.getChiffreAffaires()));
        nombreVentesLabel.setText(String.valueOf(bilan.getNombreVentes()));
        annulationsLabel.setText(String.valueOf(bilan.getNombreAnnulations()));
        panierMoyenLabel.setText(AffichageVente.montant(bilan.getPanierMoyen()));
    }
}
