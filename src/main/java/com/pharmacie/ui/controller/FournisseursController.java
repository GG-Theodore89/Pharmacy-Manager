package com.pharmacie.ui.controller;

import com.pharmacie.dto.FournisseurForm;
import com.pharmacie.model.Fournisseur;
import com.pharmacie.service.FournisseurService;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;

import java.util.List;
import java.util.Locale;

public class FournisseursController {

    private final FournisseurService fournisseurService;
    private Fournisseur fournisseurSelectionne;
    private boolean actualisation;

    @FXML private CheckBox actifsCheckBox;
    @FXML private TextField rechercheField;
    @FXML private TableView<Fournisseur> fournisseursTable;
    @FXML private TableColumn<Fournisseur, Integer> idCol;
    @FXML private TableColumn<Fournisseur, String> nomCol;
    @FXML private TableColumn<Fournisseur, String> telephoneCol;
    @FXML private TableColumn<Fournisseur, String> emailCol;
    @FXML private TableColumn<Fournisseur, String> adresseCol;
    @FXML private TableColumn<Fournisseur, String> statutCol;
    @FXML private Label ficheLabel;
    @FXML private TextField nomField;
    @FXML private TextField telephoneField;
    @FXML private TextField emailField;
    @FXML private TextField adresseField;
    @FXML private Button enregistrerButton;
    @FXML private Button statutButton;
    @FXML private Label messageLabel;

    public FournisseursController(FournisseurService fournisseurService) {
        this.fournisseurService = fournisseurService;
    }

    @FXML
    private void initialize() {
        idCol.setCellValueFactory(new PropertyValueFactory<>("id"));
        nomCol.setCellValueFactory(new PropertyValueFactory<>("nom"));
        telephoneCol.setCellValueFactory(new PropertyValueFactory<>("telephone"));
        emailCol.setCellValueFactory(new PropertyValueFactory<>("email"));
        adresseCol.setCellValueFactory(new PropertyValueFactory<>("adresse"));
        statutCol.setCellValueFactory(cellule -> new ReadOnlyStringWrapper(
            cellule.getValue().isActif() ? "Actif" : "Inactif"));
        CellulesStock.texteComplet(nomCol);
        CellulesStock.texteComplet(emailCol);
        CellulesStock.texteComplet(adresseCol);
        fournisseursTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        fournisseursTable.getSelectionModel().selectedItemProperty().addListener(
            (observable, ancien, fournisseur) -> {
                if (!actualisation && fournisseur != null) {
                    remplirFormulaire(fournisseur);
                }
            });

        remplirFormulaire(null);
    }

    @FXML
    public void actualiser() {
        UiFeedback.executer(() -> {
            String recherche = UiFeedback.texte(rechercheField).toLowerCase(Locale.ROOT);
            List<Fournisseur> fournisseurs = actifsCheckBox.isSelected()
                ? fournisseurService.listerActifs() : fournisseurService.lister();
            actualisation = true;
            try {
                fournisseursTable.getSelectionModel().clearSelection();
                fournisseursTable.getItems().setAll(fournisseurs.stream()
                    .filter(fournisseur -> fournisseur.getNom().toLowerCase(Locale.ROOT).contains(recherche)).toList());
                fournisseursTable.sort();
                if (fournisseurSelectionne != null) {
                    fournisseursTable.getItems().stream()
                        .filter(fournisseur -> fournisseur.getId() == fournisseurSelectionne.getId())
                        .findFirst().ifPresent(fournisseursTable.getSelectionModel()::select);
                }
            } finally {
                actualisation = false;
            }
        }, () -> {});
    }

    @FXML
    private void handleNouvelleFiche() {
        fournisseursTable.getSelectionModel().clearSelection();
        remplirFormulaire(null);
        messageLabel.setText("");
        nomField.requestFocus();
    }

    @FXML
    private void handleEnregistrer() {
        Fournisseur selection = fournisseurSelectionne;
        FournisseurForm formulaire = new FournisseurForm(
            UiFeedback.texte(nomField), UiFeedback.texte(telephoneField),
            UiFeedback.texte(emailField), UiFeedback.texte(adresseField));
        UiFeedback.executer(() -> {
            Fournisseur enregistre = selection == null
                ? fournisseurService.ajouter(formulaire)
                : fournisseurService.modifier(selection.getId(), formulaire);
            String action = selection == null ? " ajouté." : " modifié.";
            remplirFormulaire(enregistre);
            messageLabel.setText("Fournisseur n° " + enregistre.getId() + action);
        }, this::actualiser);
    }

    @FXML
    private void handleChangerStatut() {
        Fournisseur selection = fournisseurSelectionne;
        if (selection == null) {
            return;
        }
        int id = selection.getId();
        boolean actif = selection.isActif();
        UiFeedback.executer(() -> {
            if (actif) {
                fournisseurService.desactiver(id);
            } else {
                fournisseurService.reactiver(id);
            }
            selection.setActif(!actif);
            statutButton.setText(actif ? "Réactiver" : "Désactiver");
            messageLabel.setText("Fournisseur n° " + id + (actif ? " désactivé." : " réactivé."));
        }, this::actualiser);
    }

    private void remplirFormulaire(Fournisseur fournisseur) {
        fournisseurSelectionne = fournisseur;
        if (fournisseur == null) {
            ficheLabel.setText("Nouveau fournisseur");
            nomField.clear();
            telephoneField.clear();
            emailField.clear();
            adresseField.clear();
            enregistrerButton.setText("Ajouter le fournisseur");
            statutButton.setText("Désactiver");
            statutButton.setDisable(true);
            return;
        }

        ficheLabel.setText("Fournisseur n° " + fournisseur.getId());
        nomField.setText(fournisseur.getNom());
        telephoneField.setText(fournisseur.getTelephone());
        emailField.setText(fournisseur.getEmail());
        adresseField.setText(fournisseur.getAdresse());
        enregistrerButton.setText("Enregistrer les modifications");
        statutButton.setText(fournisseur.isActif() ? "Désactiver" : "Réactiver");
        statutButton.setDisable(false);
    }
}
