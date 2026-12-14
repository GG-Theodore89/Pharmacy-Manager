package com.pharmacie.ui.controller;

import com.pharmacie.dto.ApproForm;
import com.pharmacie.dto.LigneApproForm;
import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.model.Approvisionnement;
import com.pharmacie.model.Fournisseur;
import com.pharmacie.model.Lot;
import com.pharmacie.model.Produit;
import com.pharmacie.model.Utilisateur;
import com.pharmacie.security.SessionManager;
import com.pharmacie.service.ApprovisionnementService;
import com.pharmacie.service.FournisseurService;
import com.pharmacie.service.ProduitService;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

public class ApprovisionnementsController {

    private final ApprovisionnementService approvisionnementService;
    private final ProduitService produitService;
    private final FournisseurService fournisseurService;
    private final SessionManager sessionManager;
    private Runnable ouvrirCatalogue;
    private LigneSaisie ligneEnEdition;

    @FXML private ScrollPane historiquePane;
    @FXML private ScrollPane receptionPane;
    @FXML private TableView<LigneHistorique> historiqueTable;
    @FXML private TableColumn<LigneHistorique, Integer> idCol;
    @FXML private TableColumn<LigneHistorique, LocalDate> dateCol;
    @FXML private TableColumn<LigneHistorique, String> fournisseurCol;
    @FXML private TableColumn<LigneHistorique, String> produitCol;
    @FXML private TableColumn<LigneHistorique, String> lotCol;
    @FXML private TableColumn<LigneHistorique, Integer> quantiteCol;
    @FXML private TableColumn<LigneHistorique, LocalDate> peremptionCol;
    @FXML private Label detailLabel;
    @FXML private Label messageHistorique;

    @FXML private ComboBox<Fournisseur> fournisseurCombo;
    @FXML private DatePicker dateReceptionPicker;
    @FXML private Label utilisateurLabel;
    @FXML private TextField rechercheProduitField;
    @FXML private ComboBox<Produit> produitReceptionCombo;
    @FXML private TextField numeroLotField;
    @FXML private DatePicker datePeremptionPicker;
    @FXML private TextField quantiteField;
    @FXML private Button ajouterLotButton;
    @FXML private Button modifierLotButton;
    @FXML private Button retirerLotButton;
    @FXML private TableView<LigneSaisie> lotsSaisisTable;
    @FXML private TableColumn<LigneSaisie, String> produitSaisiCol;
    @FXML private TableColumn<LigneSaisie, String> numeroSaisiCol;
    @FXML private TableColumn<LigneSaisie, Integer> quantiteSaisieCol;
    @FXML private TableColumn<LigneSaisie, LocalDate> peremptionSaisieCol;
    @FXML private Label totalRecueLabel;
    @FXML private Label messageSaisie;

    public ApprovisionnementsController(ApprovisionnementService approvisionnementService,
                                         ProduitService produitService,
                                         FournisseurService fournisseurService,
                                         SessionManager sessionManager) {
        this.approvisionnementService = approvisionnementService;
        this.produitService = produitService;
        this.fournisseurService = fournisseurService;
        this.sessionManager = sessionManager;
    }

    @FXML
    private void initialize() {
        Utilisateur utilisateur = sessionManager.getUtilisateurConnecte();
        utilisateurLabel.setText(utilisateur == null ? ""
            : "Enregistré par " + utilisateur.getPrenom() + " " + utilisateur.getNom());
        produitReceptionCombo.setConverter(StockController.selecteurProduit());
        fournisseurCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Fournisseur fournisseur) {
                return fournisseur == null ? "" : fournisseur.getNom();
            }

            @Override
            public Fournisseur fromString(String texte) {
                throw new UnsupportedOperationException();
            }
        });
        idCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().reception().getId()));
        dateCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().reception().getDateReception()));
        fournisseurCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().fournisseur()));
        produitCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().produit()));
        lotCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().lot().getNumeroLot()));
        CellulesStock.texteComplet(fournisseurCol);
        CellulesStock.texteComplet(produitCol);
        CellulesStock.texteComplet(lotCol);
        quantiteCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().lot().getQuantiteInitiale()));
        peremptionCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().lot().getDatePeremption()));
        historiqueTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        historiqueTable.getSelectionModel().selectedItemProperty().addListener((observable, ancienne, ligne) ->
            detailLabel.setText(ligne == null ? "" :
                "Saisi le " + ligne.reception().getDateApprovisionnement()
                    + " · Utilisateur n° " + ligne.reception().getUtilisateurId()));

        produitSaisiCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().produit().getNom()));
        numeroSaisiCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().formulaire().getNumeroLot()));
        CellulesStock.texteComplet(produitSaisiCol);
        CellulesStock.texteComplet(numeroSaisiCol);
        quantiteSaisieCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().formulaire().getQuantiteRecue()));
        peremptionSaisieCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().formulaire().getDatePeremption()));
        lotsSaisisTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        var selectionVide = lotsSaisisTable.getSelectionModel().selectedItemProperty().isNull();
        modifierLotButton.disableProperty().bind(selectionVide);
        retirerLotButton.disableProperty().bind(selectionVide);
        afficherTotal();
    }

    public void setOuvrirCatalogue(Runnable ouvrirCatalogue) {
        this.ouvrirCatalogue = ouvrirCatalogue;
    }

    public void ouvrirSaisie() {
        afficherSaisie(true);
    }

    public void actualiser() {
        if (receptionPane.isVisible()) {
            UiFeedback.executer(() -> {
                actualiserFournisseurs();
                chargerProduits();
            }, () -> {});
        } else {
            handleHistorique();
        }
    }

    @FXML
    private void handleNouvelleReception() {
        ouvrirSaisie();
        actualiser();
    }

    @FXML
    private void handleRetourHistorique() {
        afficherSaisie(false);
        handleHistorique();
    }

    private void afficherSaisie(boolean saisie) {
        receptionPane.setVisible(saisie);
        receptionPane.setManaged(saisie);
        historiquePane.setVisible(!saisie);
        historiquePane.setManaged(!saisie);
    }

    private void actualiserFournisseurs() {
        Fournisseur selection = fournisseurCombo.getValue();
        var fournisseurs = fournisseurService.listerActifs();
        fournisseurCombo.getItems().setAll(fournisseurs);
        if (selection != null) {
            fournisseurCombo.setValue(fournisseurs.stream().filter(fournisseur -> fournisseur.getId() == selection.getId())
                .findFirst().orElse(selection));
        }
    }

    @FXML
    private void handleSansFournisseur() {
        fournisseurCombo.setValue(null);
    }

    @FXML
    private void handleRechercherProduit() {
        UiFeedback.executer(this::chargerProduits, () -> {
            if (produitReceptionCombo.getItems().size() == 1) {
                produitReceptionCombo.getSelectionModel().selectFirst();
            }
        });
    }

    private void chargerProduits() {
        Produit selection = produitReceptionCombo.getValue();
        var produits = produitService.rechercher(UiFeedback.texte(rechercheProduitField));
        produitReceptionCombo.getItems().setAll(produits);
        if (selection != null) {
            produitReceptionCombo.setValue(produits.stream().filter(produit -> produit.getId() == selection.getId())
                .findFirst().orElse(selection));
        }
    }

    @FXML
    private void handleOuvrirCatalogue() {
        if (ouvrirCatalogue != null) {
            ouvrirCatalogue.run();
        }
    }

    @FXML
    private void handleAjouterLot() {
        UiFeedback.executer(() -> {
            LigneSaisie ligne = lireLot();
            if (ligneEnEdition == null) {
                lotsSaisisTable.getItems().add(ligne);
            } else {
                lotsSaisisTable.getItems().set(lotsSaisisTable.getItems().indexOf(ligneEnEdition), ligne);
            }
            effacerLot();
            afficherTotal();
        }, () -> {});
    }

    @FXML
    private void handleModifierLot() {
        LigneSaisie selection = lotsSaisisTable.getSelectionModel().getSelectedItem();
        if (selection == null) {
            return;
        }
        if (lotEnCours()) {
            UiFeedback.erreur(new DonneeInvalideException("Terminez ou effacez la saisie du lot en cours."));
            return;
        }
        ligneEnEdition = selection;
        var ligne = selection.formulaire();
        produitReceptionCombo.setValue(selection.produit());
        numeroLotField.setText(ligne.getNumeroLot());
        quantiteField.setText(String.valueOf(ligne.getQuantiteRecue()));
        datePeremptionPicker.setValue(ligne.getDatePeremption());
        ajouterLotButton.setText("Appliquer la modification");
        messageSaisie.setText("Lot en modification.");
        receptionPane.setVvalue(0);
        numeroLotField.requestFocus();
    }

    @FXML
    private void handleRetirerLot() {
        int index = lotsSaisisTable.getSelectionModel().getSelectedIndex();
        if (index >= 0) {
            if (lotsSaisisTable.getItems().remove(index) == ligneEnEdition) {
                effacerLot();
            }
            afficherTotal();
        }
    }

    @FXML
    private void handleEffacerLot() {
        effacerLot();
    }

    private LigneSaisie lireLot() {
        Produit produit = produitReceptionCombo.getValue();
        if (produit == null) {
            throw new DonneeInvalideException("Sélectionnez un produit.");
        }
        String numero = UiFeedback.texte(numeroLotField);
        if (numero.isEmpty()) {
            throw new DonneeInvalideException("Le numéro de lot est obligatoire.");
        }
        int quantite = UiFeedback.entier(quantiteField, "La quantité");
        if (quantite <= 0) {
            throw new DonneeInvalideException("La quantité reçue doit être strictement positive.");
        }
        return new LigneSaisie(produit, new LigneApproForm(produit.getId(), numero,
            UiFeedback.date(datePeremptionPicker, "La date de péremption"), quantite));
    }

    private boolean lotEnCours() {
        return ligneEnEdition != null || !UiFeedback.texte(numeroLotField).isEmpty()
            || !UiFeedback.texte(quantiteField).isEmpty() || datePeremptionPicker.getValue() != null;
    }

    @FXML
    private void handleEnregistrer() {
        UiFeedback.executer(() -> {
            Utilisateur utilisateur = sessionManager.getUtilisateurConnecte();
            if (utilisateur == null) {
                throw new DonneeInvalideException("Connectez-vous avant d’enregistrer un approvisionnement.");
            }
            if (lotEnCours()) {
                throw new DonneeInvalideException("Ajoutez le lot en cours ou appliquez sa modification avant de confirmer.");
            }
            Fournisseur fournisseur = fournisseurCombo.getValue();
            Integer fournisseurId = fournisseur == null ? null : fournisseur.getId();
            if (fournisseurId != null && fournisseurService.listerActifs().stream()
                    .noneMatch(actif -> actif.getId() == fournisseurId)) {
                throw new DonneeInvalideException("Le fournisseur sélectionné n’est plus actif. Choisissez un autre fournisseur ou « Sans fournisseur ».");
            }
            var lignes = lotsSaisisTable.getItems().stream().map(LigneSaisie::formulaire).toList();
            ApproForm formulaire = new ApproForm(fournisseurId,
                UiFeedback.date(dateReceptionPicker, "La date de réception"), lignes);
            Approvisionnement reception = approvisionnementService.enregistrer(formulaire, utilisateur.getId());
            handleEffacer();
            messageHistorique.setText("Approvisionnement n° " + reception.getId()
                + " enregistré · " + lignes.size() + " lot(s).");
            afficherSaisie(false);
        }, this::handleHistorique);
    }

    @FXML
    private void handleHistorique() {
        UiFeedback.executer(() -> {
            Map<Integer, String> nomsProduits = new HashMap<>();
            produitService.rechercher("").forEach(produit -> nomsProduits.put(produit.getId(), produit.getNom()));
            produitService.listerDesactives().forEach(produit -> nomsProduits.put(produit.getId(), produit.getNom()));
            Map<Integer, String> nomsFournisseurs = new HashMap<>();
            fournisseurService.lister().forEach(fournisseur -> nomsFournisseurs.put(fournisseur.getId(), fournisseur.getNom()));
            var lignes = approvisionnementService.historique().stream()
                .flatMap(reception -> reception.getLots().stream().map(lot -> new LigneHistorique(
                    reception, lot, nomsProduits.getOrDefault(lot.getProduitId(), "Produit n° " + lot.getProduitId()),
                    reception.getFournisseurId() == null ? "Sans fournisseur" : nomsFournisseurs.getOrDefault(
                        reception.getFournisseurId(), "Fournisseur n° " + reception.getFournisseurId()))))
                .toList();
            historiqueTable.getItems().setAll(lignes);
            historiqueTable.sort();
        }, () -> {});
    }

    @FXML
    private void handleEffacer() {
        effacerLot();
        lotsSaisisTable.getItems().clear();
        dateReceptionPicker.setValue(null);
        fournisseurCombo.setValue(null);
        produitReceptionCombo.setValue(null);
        rechercheProduitField.clear();
        afficherTotal();
    }

    private void effacerLot() {
        ligneEnEdition = null;
        numeroLotField.clear();
        quantiteField.clear();
        datePeremptionPicker.setValue(null);
        ajouterLotButton.setText("Ajouter le lot");
        messageSaisie.setText("");
    }

    private void afficherTotal() {
        long total = lotsSaisisTable.getItems().stream().mapToLong(ligne -> ligne.formulaire().getQuantiteRecue()).sum();
        totalRecueLabel.setText(String.valueOf(total));
    }

    private record LigneSaisie(Produit produit, LigneApproForm formulaire) {
    }

    private record LigneHistorique(Approvisionnement reception, Lot lot, String produit, String fournisseur) {
    }
}
