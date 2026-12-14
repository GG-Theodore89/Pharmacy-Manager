package com.pharmacie.ui.controller;

import com.pharmacie.dto.ProduitForm;
import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.model.Medicament;
import com.pharmacie.model.Produit;
import com.pharmacie.model.TypeProduit;
import com.pharmacie.service.ProduitService;
import com.pharmacie.service.StockService;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

public class ProduitsController {

    private final ProduitService produitService;
    private final StockService stockService;
    private final Map<Integer, Integer> stockVendable = new HashMap<>();
    private Produit produitSelectionne;
    private boolean actualisation;
    private Consumer<Produit> consulterLots;

    @FXML private ScrollPane produitsPane;
    @FXML private TextField rechercheField;
    @FXML private CheckBox inactifsCheckBox;
    @FXML private TableView<Produit> resultatsTable;
    @FXML private TableColumn<Produit, String> nomCol;
    @FXML private TableColumn<Produit, String> typeCol;
    @FXML private TableColumn<Produit, BigDecimal> prixCol;
    @FXML private TableColumn<Produit, Integer> stockCol;
    @FXML private TableColumn<Produit, Integer> seuilCol;
    @FXML private TableColumn<Produit, String> actifCol;
    @FXML private TableColumn<Produit, String> ordonnanceCol;

    @FXML private ComboBox<TypeProduit> typeComboBox;
    @FXML private TextField nomField;
    @FXML private TextField descriptionField;
    @FXML private TextField prixField;
    @FXML private TextField seuilField;
    @FXML private CheckBox actifCheckBox;
    @FXML private CheckBox surOrdonnanceCheckBox;
    @FXML private TextField nouveauSeuilField;
    @FXML private Label ficheLabel;
    @FXML private Label messageLabel;
    @FXML private Button enregistrerButton;
    @FXML private Button statutButton;
    @FXML private Button seuilButton;
    @FXML private Button lotsButton;

    public ProduitsController(ProduitService produitService, StockService stockService) {
        this.produitService = produitService;
        this.stockService = stockService;
    }

    @FXML
    private void initialize() {
        typeComboBox.getItems().setAll(TypeProduit.values());
        typeComboBox.setConverter(new StringConverter<>() {
            @Override public String toString(TypeProduit type) {
                return type == null ? "" : libelleType(type);
            }

            @Override public TypeProduit fromString(String texte) {
                throw new UnsupportedOperationException();
            }
        });
        surOrdonnanceCheckBox.disableProperty().bind(
            typeComboBox.valueProperty().isNotEqualTo(TypeProduit.MEDICAMENT));
        nomCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().getNom()));
        CellulesStock.texteComplet(nomCol);
        typeCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(libelleType(typeDe(ligne.getValue()))));
        prixCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().getPrixVente()));
        stockCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(stockVendable.get(ligne.getValue().getId())));
        seuilCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().getSeuilAlerte()));
        actifCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().isActif() ? "Actif" : "Inactif"));
        ordonnanceCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(
            ligne.getValue() instanceof Medicament medicament ? (medicament.isSurOrdonnance() ? "Oui" : "Non") : "—"));
        resultatsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        resultatsTable.getSelectionModel().selectedItemProperty().addListener((observable, ancienne, produit) -> {
            if (!actualisation && produit != null) {
                remplirFormulaire(produit);
            }
        });
        handleEffacerFormulaire();
    }

    public void setConsulterLots(Consumer<Produit> consulterLots) {
        this.consulterLots = consulterLots;
    }

    @FXML
    public void actualiser() {
        UiFeedback.executer(() -> {
            String recherche = UiFeedback.texte(rechercheField);
            var produits = new ArrayList<>(produitService.rechercher(recherche));
            if (inactifsCheckBox.isSelected()) {
                String filtre = recherche.toLowerCase(Locale.ROOT);
                produitService.listerDesactives().stream()
                    .filter(produit -> produit.getNom().toLowerCase(Locale.ROOT).contains(filtre))
                    .forEach(produits::add);
            }
            Map<Integer, Integer> quantites = new HashMap<>();
            for (Produit produit : produits) {
                quantites.put(produit.getId(), stockService.calculerStock(produit.getId()));
            }
            stockVendable.clear();
            stockVendable.putAll(quantites);
            actualisation = true;
            try {
                resultatsTable.getSelectionModel().clearSelection();
                resultatsTable.getItems().setAll(produits);
                if (produitSelectionne != null) {
                    produits.stream().filter(produit -> produit.getId() == produitSelectionne.getId())
                        .findFirst().ifPresent(resultatsTable.getSelectionModel()::select);
                }
                resultatsTable.sort();
            } finally {
                actualisation = false;
            }
        }, () -> {});
    }

    @FXML
    private void handleAfficherTous() {
        rechercheField.clear();
        inactifsCheckBox.setSelected(true);
        actualiser();
    }

    @FXML
    private void handleEnregistrer() {
        UiFeedback.executer(() -> {
            boolean creation = produitSelectionne == null;
            Produit produit = creation ? produitService.ajouter(formulaire())
                : produitService.modifier(produitSelectionne.getId(), formulaire());
            if (actifCheckBox.isSelected() != produit.isActif()) {
                changerEtat(produit, actifCheckBox.isSelected());
            }
            remplirFormulaire(produit);
            messageLabel.setText(creation ? "Produit ajouté." : "Produit modifié.");
        }, this::actualiser);
    }

    @FXML
    private void handleChangerEtat() {
        if (produitSelectionne == null) {
            return;
        }
        UiFeedback.executer(() -> {
            changerEtat(produitSelectionne, !produitSelectionne.isActif());
            actifCheckBox.setSelected(produitSelectionne.isActif());
            if (!produitSelectionne.isActif()) {
                inactifsCheckBox.setSelected(true);
            }
            afficherActions();
            messageLabel.setText(produitSelectionne.isActif() ? "Produit réactivé." : "Produit désactivé.");
        }, this::actualiser);
    }

    private void changerEtat(Produit produit, boolean actif) {
        if (actif) {
            produitService.activer(produit.getId());
        } else {
            produitService.desactiver(produit.getId());
        }
        produit.setActif(actif);
    }

    @FXML
    private void handleDefinirSeuil() {
        if (produitSelectionne == null) {
            return;
        }
        UiFeedback.executer(() -> {
            int seuil = UiFeedback.entier(nouveauSeuilField, "Le seuil");
            produitService.definirSeuil(produitSelectionne.getId(), seuil);
            seuilField.setText(String.valueOf(seuil));
            messageLabel.setText("Seuil d’alerte enregistré.");
        }, this::actualiser);
    }

    @FXML
    private void handleVoirLots() {
        if (produitSelectionne != null && consulterLots != null) {
            consulterLots.accept(produitSelectionne);
        }
    }

    @FXML
    private void handleNouveauProduit() {
        handleEffacerFormulaire();
        produitsPane.setVvalue(1);
        nomField.requestFocus();
    }

    private void handleEffacerFormulaire() {
        produitSelectionne = null;
        resultatsTable.getSelectionModel().clearSelection();
        typeComboBox.setValue(TypeProduit.MEDICAMENT);
        nomField.clear();
        descriptionField.clear();
        prixField.clear();
        seuilField.clear();
        nouveauSeuilField.clear();
        actifCheckBox.setSelected(true);
        surOrdonnanceCheckBox.setSelected(false);
        messageLabel.setText("");
        afficherActions();
    }

    private ProduitForm formulaire() {
        String nom = UiFeedback.texte(nomField);
        String description = UiFeedback.texte(descriptionField);
        BigDecimal prix = UiFeedback.montant(prixField, "Le prix de vente");
        int seuil = UiFeedback.entier(seuilField, "Le seuil d’alerte");
        TypeProduit type = typeComboBox.getValue();
        if (type == null) {
            throw new DonneeInvalideException("Le type du produit est obligatoire.");
        }
        return switch (type) {
            case MEDICAMENT -> ProduitForm.pourMedicament(
                nom, description, prix, seuil, surOrdonnanceCheckBox.isSelected());
            case PARAPHARMACIE -> ProduitForm.pourParapharmacie(nom, description, prix, seuil);
        };
    }

    private void remplirFormulaire(Produit produit) {
        produitSelectionne = produit;
        typeComboBox.setValue(typeDe(produit));
        nomField.setText(produit.getNom());
        descriptionField.setText(produit.getDescription());
        prixField.setText(produit.getPrixVente().toPlainString());
        seuilField.setText(String.valueOf(produit.getSeuilAlerte()));
        nouveauSeuilField.setText(String.valueOf(produit.getSeuilAlerte()));
        actifCheckBox.setSelected(produit.isActif());
        surOrdonnanceCheckBox.setSelected(produit instanceof Medicament medicament && medicament.isSurOrdonnance());
        messageLabel.setText("");
        afficherActions();
    }

    private void afficherActions() {
        boolean creation = produitSelectionne == null;
        ficheLabel.setText(creation ? "Nouveau produit" : "Fiche produit n° " + produitSelectionne.getId());
        enregistrerButton.setText(creation ? "Ajouter le produit" : "Enregistrer les modifications");
        statutButton.setText(creation || produitSelectionne.isActif() ? "Désactiver" : "Réactiver");
        statutButton.setDisable(creation);
        nouveauSeuilField.setDisable(creation);
        seuilButton.setDisable(creation);
        lotsButton.setDisable(creation);
    }

    private static String libelleType(TypeProduit type) {
        return type == TypeProduit.MEDICAMENT ? "Médicament" : "Parapharmacie";
    }

    private static TypeProduit typeDe(Produit produit) {
        return produit instanceof Medicament ? TypeProduit.MEDICAMENT : TypeProduit.PARAPHARMACIE;
    }
}
