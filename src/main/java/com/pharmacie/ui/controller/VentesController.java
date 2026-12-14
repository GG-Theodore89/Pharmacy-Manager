package com.pharmacie.ui.controller;

import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.model.Utilisateur;
import com.pharmacie.model.Vente;
import com.pharmacie.security.SessionManager;
import com.pharmacie.service.VenteService;
import com.pharmacie.ui.AppState;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

import java.time.LocalDate;

public class VentesController {

    private final VenteService venteService;
    private final AppState appState;
    private final SessionManager sessionManager;

    @FXML private Label utilisateurLabel;
    @FXML private Label resultatLabel;
    @FXML private Label venteSelectionLabel;
    @FXML private TextField rechercheField;
    @FXML private TextField motifField;
    @FXML private TableView<Vente> ventesAnnulationTable;
    @FXML private TableColumn<Vente, Integer> referenceCol;
    @FXML private TableColumn<Vente, String> dateCol;
    @FXML private TableColumn<Vente, String> montantCol;
    @FXML private TableColumn<Vente, String> statutCol;

    private Vente venteSelectionnee;

    public VentesController(VenteService venteService, AppState appState, SessionManager sessionManager) {
        this.venteService = venteService;
        this.appState = appState;
        this.sessionManager = sessionManager;
    }

    @FXML
    private void initialize() {
        var utilisateur = sessionManager.getUtilisateurConnecte();
        utilisateurLabel.setText(utilisateur == null ? ""
            : "Session de " + utilisateur.getPrenom() + " " + utilisateur.getNom());
        referenceCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(ligne.getValue().getId()));
        dateCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(AffichageVente.date(ligne.getValue().getDateVente())));
        montantCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(AffichageVente.montant(ligne.getValue().getMontantTotal())));
        statutCol.setCellValueFactory(ligne -> new ReadOnlyObjectWrapper<>(AffichageVente.statut(ligne.getValue())));
        ventesAnnulationTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        ventesAnnulationTable.getSelectionModel().selectedItemProperty().addListener((observable, ancienne, vente) -> {
            if (vente != null) {
                selectionner(vente);
            }
        });
    }

    @FXML
    private void handleRechercher() {
        UiFeedback.executer(() -> {
            String texte = UiFeedback.texte(rechercheField);
            LocalDate fin = LocalDate.now();
            Integer id = referenceVente(texte);
            var ventes = id == null
                ? venteService.rechercherVentes(null, texte, fin.minusDays(30), fin)
                : venteService.rechercherVentes(id, null, null, null);
            ventesAnnulationTable.getSelectionModel().clearSelection();
            ventesAnnulationTable.getItems().setAll(ventes);
            if (ventes.size() == 1) {
                ventesAnnulationTable.getSelectionModel().selectFirst();
            } else if (venteSelectionnee != null) {
                ventes.stream().filter(vente -> vente.getId() == venteSelectionnee.getId()).findFirst()
                    .ifPresentOrElse(ventesAnnulationTable.getSelectionModel()::select, () -> selectionner(null));
            }
            resultatLabel.setText(ventes.size() + " vente(s) trouvée(s).");
        }, () -> {});
    }

    private static Integer referenceVente(String texte) {
        try {
            return Integer.valueOf(texte);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private void selectionner(Vente vente) {
        if (vente == null || venteSelectionnee == null || vente.getId() != venteSelectionnee.getId()) {
            motifField.clear();
        }
        venteSelectionnee = vente;
        if (vente != null) {
            appState.setVenteSelectionnee(vente);
        }
        venteSelectionLabel.setText(vente == null ? "Sélectionnez une vente."
            : "Vente n° " + vente.getId() + " · " + AffichageVente.statut(vente)
              + " · " + AffichageVente.montant(vente.getMontantTotal()));
    }

    public void actualiser() {
        Vente vente = appState.getVenteSelectionnee();
        if (vente == null) {
            rechercheField.requestFocus();
        } else if (venteSelectionnee == null || vente.getId() != venteSelectionnee.getId()) {
            rechercheField.setText(String.valueOf(vente.getId()));
            handleRechercher();
        }
    }

    @FXML
    private void handleAnnulerVente() {
        UiFeedback.executer(() -> {
            Utilisateur utilisateur = sessionManager.getUtilisateurConnecte();
            if (utilisateur == null) {
                throw new DonneeInvalideException("Connectez-vous avant d’annuler une vente.");
            }
            if (venteSelectionnee == null) {
                throw new DonneeInvalideException("Sélectionnez une vente à annuler.");
            }
            int id = venteSelectionnee.getId();
            venteService.annulerVente(id, utilisateur.getId(), UiFeedback.texte(motifField));
            motifField.clear();
            resultatLabel.setText("Vente n° " + id + " annulée.");
            Vente enregistree = venteService.consulterVente(id);
            selectionner(enregistree);
            var ventes = ventesAnnulationTable.getItems();
            for (int index = 0; index < ventes.size(); index++) {
                if (ventes.get(index).getId() == id) {
                    ventes.set(index, enregistree);
                    ventesAnnulationTable.getSelectionModel().select(index);
                    break;
                }
            }
        }, () -> {});
    }
}
