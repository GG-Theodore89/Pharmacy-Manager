package com.pharmacie.ui.controller;

import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.model.Utilisateur;
import com.pharmacie.model.Vente;
import com.pharmacie.security.SessionManager;
import com.pharmacie.service.VenteService;
import com.pharmacie.ui.AppState;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TreeView;

import java.time.LocalDate;
import java.util.List;

public class VentesController {

    private final VenteService venteService;
    private final AppState appState;
    private final SessionManager sessionManager;

    @FXML private Label utilisateurLabel;
    @FXML private Label resultatLabel;
    @FXML private TextField rechercheField;
    @FXML private TreeView<Object> arbreSelection;
    @FXML private TextField venteIdField;
    @FXML private TextField motifField;

    public VentesController(VenteService venteService,
                            AppState appState,
                            SessionManager sessionManager) {
        this.venteService = venteService;
        this.appState = appState;
        this.sessionManager = sessionManager;
    }

    @FXML
    private void initialize() {
        Utilisateur utilisateur = sessionManager.getUtilisateurConnecte();
        utilisateurLabel.setText(utilisateur == null
            ? "Aucun utilisateur connecté."
            : "Utilisateur : " + utilisateur.getPrenom() + " " + utilisateur.getNom());

        ArbreSelection.configurer(
            arbreSelection,
            valeur -> valeur instanceof Vente vente
                ? "Vente n° " + vente.getId() + " — " + vente.getMontantTotal().toPlainString()
                : String.valueOf(valeur),
            this::selectionner
        );
    }

    @FXML
    private void handleRechercher() {
        String texte = UiFeedback.texte(rechercheField);
        LocalDate fin = LocalDate.now();
        LocalDate debut = fin.minusDays(30);
        UiFeedback.executer(
            () -> {
                Integer id = referenceVente(texte);
                List<Vente> ventes = id == null
                    ? venteService.rechercherVentes(null, texte, debut, fin)
                    : venteService.rechercherVentes(id, null, null, null);
                ArbreSelection.remplir(
                    arbreSelection,
                    "Résultats",
                    List.of(ArbreSelection.categorie(id == null ? "Ventes récentes" : "Vente recherchée", ventes))
                );
            },
            () -> resultatLabel.setText("Recherche terminée.")
        );
    }

    private Integer referenceVente(String texte) {
        try {
            return Integer.valueOf(texte);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private void selectionner(Object valeur) {
        if (valeur instanceof Vente vente) {
            if (!String.valueOf(vente.getId()).equals(venteIdField.getText())) {
                motifField.clear();
            }
            venteIdField.setText(String.valueOf(vente.getId()));
            appState.setVenteSelectionnee(vente);
            resultatLabel.setText("Vente n° " + vente.getId() + " sélectionnée pour annulation.");
        }
    }

    public void actualiser() {
        Vente vente = appState.getVenteSelectionnee();
        if (vente == null) {
            rechercheField.requestFocus();
        } else if (!String.valueOf(vente.getId()).equals(venteIdField.getText())) {
            selectionner(vente);
        }
    }

    @FXML
    private void handleAnnulerVente() {
        Utilisateur utilisateur = sessionManager.getUtilisateurConnecte();
        if (utilisateur == null) {
            UiFeedback.erreur(new DonneeInvalideException(
                "Connectez-vous avant d'annuler une vente."
            ));
            return;
        }

        UiFeedback.executer(
            () -> {
                int venteId = UiFeedback.entier(venteIdField, "L'identifiant de la vente");
                venteService.annulerVente(venteId, utilisateur.getId(), UiFeedback.texte(motifField));
                motifField.clear();
                resultatLabel.setText("Vente n° " + venteId + " annulée.");
                appState.setVenteSelectionnee(venteService.consulterVente(venteId));
            },
            () -> {}
        );
    }
}
