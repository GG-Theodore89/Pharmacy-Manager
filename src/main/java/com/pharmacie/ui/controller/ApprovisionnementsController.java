package com.pharmacie.ui.controller;

import com.pharmacie.dto.ApproForm;
import com.pharmacie.dto.LigneApproForm;
import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.model.Approvisionnement;
import com.pharmacie.model.Lot;
import com.pharmacie.model.Produit;
import com.pharmacie.model.Utilisateur;
import com.pharmacie.security.SessionManager;
import com.pharmacie.service.ApprovisionnementService;
import com.pharmacie.service.ProduitService;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TreeView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class ApprovisionnementsController {

    private final ApprovisionnementService approvisionnementService;
    private final ProduitService produitService;
    private final SessionManager sessionManager;

    @FXML private TextField rechercheField;
    @FXML private TreeView<Object> arbreSelection;
    @FXML private TextField produitIdField;
    @FXML private TextField numeroLotField;
    @FXML private DatePicker dateReceptionPicker;
    @FXML private DatePicker datePeremptionPicker;
    @FXML private TextField quantiteField;
    @FXML private TextField fournisseurField;
    @FXML private ListView<LigneApproForm> lotsSaisisList;
    @FXML private Label utilisateurLabel;
    @FXML private Label messageLabel;
    @FXML private TableView<LigneHistorique> historiqueTable;
    @FXML private TableColumn<LigneHistorique, Integer> idCol;
    @FXML private TableColumn<LigneHistorique, Integer> produitCol;
    @FXML private TableColumn<LigneHistorique, String> lotCol;
    @FXML private TableColumn<LigneHistorique, LocalDate> dateCol;
    @FXML private TableColumn<LigneHistorique, Integer> quantiteCol;
    @FXML private TableColumn<LigneHistorique, Integer> fournisseurCol;

    private record LigneHistorique(Approvisionnement reception, Lot lot) {
    }

    public ApprovisionnementsController(ApprovisionnementService approvisionnementService,
                                        ProduitService produitService,
                                        SessionManager sessionManager) {
        this.approvisionnementService = approvisionnementService;
        this.produitService = produitService;
        this.sessionManager = sessionManager;
    }

    @FXML
    private void initialize() {
        Utilisateur utilisateur = sessionManager.getUtilisateurConnecte();
        utilisateurLabel.setText(utilisateur == null
            ? "Aucun utilisateur connecté."
            : "Enregistré par " + utilisateur.getPrenom() + " " + utilisateur.getNom());

        idCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().reception().getId()));
        produitCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().lot().getProduitId()));
        lotCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().lot().getNumeroLot()));
        dateCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().reception().getDateReception()));
        quantiteCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().lot().getQuantiteInitiale()));
        fournisseurCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().reception().getFournisseurId()));

        lotsSaisisList.setCellFactory(liste -> new ListCell<>() {
            @Override
            protected void updateItem(LigneApproForm ligne, boolean vide) {
                super.updateItem(ligne, vide);
                setText(vide || ligne == null ? null : ligne.getNumeroLot()
                    + " — produit n° " + ligne.getProduitId() + " × " + ligne.getQuantiteRecue()
                    + " — " + ligne.getDatePeremption());
            }
        });

        ArbreSelection.configurer(
            arbreSelection,
            valeur -> valeur instanceof Produit produit
                ? produit.getNom()
                : valeur instanceof LigneHistorique ligne
                  ? "Lot " + ligne.lot().getNumeroLot() + " — " + ligne.reception().getDateReception()
                  : String.valueOf(valeur),
            this::selectionner
        );
    }

    @FXML
    private void handleRechercher() {
        String texte = UiFeedback.texte(rechercheField);
        UiFeedback.executer(
            () -> {
                List<Produit> produits = produitService.rechercher(texte);
                ArbreSelection.remplir(
                    arbreSelection,
                    "Résultats",
                    List.of(ArbreSelection.categorie("Produits", produits))
                );
            },
            () -> messageLabel.setText("Recherche terminée.")
        );
    }

    private void selectionner(Object valeur) {
        if (valeur instanceof Produit produit) {
            produitIdField.setText(String.valueOf(produit.getId()));
            messageLabel.setText("Produit sélectionné : " + produit.getNom());
        } else if (valeur instanceof LigneHistorique ligne) {
            Lot lot = ligne.lot();
            if (lotsSaisisList.getItems().isEmpty()) {
                Approvisionnement reception = ligne.reception();
                produitIdField.setText(String.valueOf(lot.getProduitId()));
                numeroLotField.setText(lot.getNumeroLot());
                quantiteField.setText(String.valueOf(lot.getQuantiteInitiale()));
                dateReceptionPicker.setValue(reception.getDateReception());
                datePeremptionPicker.setValue(lot.getDatePeremption());
                fournisseurField.setText(reception.getFournisseurId() == null
                    ? "" : String.valueOf(reception.getFournisseurId()));
            }
            messageLabel.setText("Approvisionnement sélectionné : lot " + lot.getNumeroLot());
        }
    }

    @FXML
    private void handleAjouterLot() {
        UiFeedback.executer(
            () -> lotsSaisisList.getItems().add(lireLot()),
            () -> {
                effacerLot();
                messageLabel.setText("Lot ajouté à la réception.");
            }
        );
    }

    @FXML
    private void handleRetirerLot() {
        int index = lotsSaisisList.getSelectionModel().getSelectedIndex();
        if (index >= 0) {
            lotsSaisisList.getItems().remove(index);
        }
    }

    private LigneApproForm lireLot() {
        String numero = UiFeedback.texte(numeroLotField);
        if (numero.isEmpty()) {
            throw new DonneeInvalideException("Le numéro de lot est obligatoire.");
        }
        return new LigneApproForm(
            UiFeedback.entier(produitIdField, "L'identifiant produit"),
            numero,
            UiFeedback.date(datePeremptionPicker, "La date de péremption"),
            UiFeedback.entier(quantiteField, "La quantité reçue")
        );
    }

    @FXML
    private void handleEnregistrer() {
        Utilisateur utilisateur = sessionManager.getUtilisateurConnecte();
        if (utilisateur == null) {
            UiFeedback.erreur(new DonneeInvalideException(
                "Connectez-vous avant d'enregistrer un approvisionnement."
            ));
            return;
        }

        UiFeedback.executer(
            () -> {
                List<LigneApproForm> lignes = new ArrayList<>(lotsSaisisList.getItems());
                if (lignes.isEmpty() || !UiFeedback.texte(produitIdField).isEmpty()
                        || !UiFeedback.texte(numeroLotField).isEmpty()
                        || !UiFeedback.texte(quantiteField).isEmpty()
                        || datePeremptionPicker.getValue() != null) {
                    lignes.add(lireLot());
                }
                ApproForm formulaire = new ApproForm(
                    UiFeedback.entierOptionnel(fournisseurField),
                    UiFeedback.date(dateReceptionPicker, "La date de réception"),
                    lignes
                );
                Approvisionnement reception = approvisionnementService.enregistrer(formulaire, utilisateur.getId());
                handleEffacer();
                messageLabel.setText("Approvisionnement n° " + reception.getId()
                    + " enregistré (" + lignes.size() + " lot(s)).");
            },
            this::handleHistorique
        );
    }

    @FXML
    private void handleHistorique() {
        UiFeedback.executer(
            () -> {
                List<LigneHistorique> lignes = approvisionnementService.historique().stream()
                    .flatMap(reception -> reception.getLots().stream()
                        .map(lot -> new LigneHistorique(reception, lot)))
                    .toList();
                historiqueTable.setItems(FXCollections.observableArrayList(lignes));
                ArbreSelection.remplir(
                    arbreSelection,
                    "Résultats",
                    List.of(ArbreSelection.categorie("Approvisionnements", lignes))
                );
            },
            () -> messageLabel.setText("Historique actualisé.")
        );
    }

    @FXML
    private void handleEffacer() {
        effacerLot();
        lotsSaisisList.getItems().clear();
        dateReceptionPicker.setValue(null);
        fournisseurField.clear();
        messageLabel.setText("");
    }

    private void effacerLot() {
        produitIdField.clear();
        numeroLotField.clear();
        datePeremptionPicker.setValue(null);
        quantiteField.clear();
    }
}
