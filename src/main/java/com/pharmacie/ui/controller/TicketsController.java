package com.pharmacie.ui.controller;

import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.model.Vente;
import com.pharmacie.service.BilanService;
import com.pharmacie.service.TicketService;
import com.pharmacie.ui.AppState;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

import java.util.stream.Collectors;

public class TicketsController {

    private final TicketService ticketService;
    private final BilanService bilanService;
    private final AppState appState;

    @FXML private Label venteLabel;
    @FXML private TextField referenceField;
    @FXML private Label messageLabel;
    @FXML private Label numeroLabel;
    @FXML private Label dateLabel;
    @FXML private Label lignesLabel;
    @FXML private Label totalLabel;

    public TicketsController(TicketService ticketService, BilanService bilanService, AppState appState) {
        this.ticketService = ticketService;
        this.bilanService = bilanService;
        this.appState = appState;
    }

    @FXML
    private void initialize() {
        actualiserVenteSelectionnee();
    }

    public void actualiserVenteSelectionnee() {
        Vente vente = venteSelectionnee();
        afficherVenteSelectionnee(vente);
        referenceField.setText(vente == null ? "" : String.valueOf(vente.getId()));
        if (vente == null || !String.valueOf(vente.getId()).equals(numeroLabel.getText())) {
            numeroLabel.setText("—");
            dateLabel.setText("—");
            lignesLabel.setText("—");
            totalLabel.setText("—");
            messageLabel.setText("");
        }
    }

    @FXML
    private void handleRechercher() {
        UiFeedback.executer(() -> {
            Vente vente = bilanService.detailVente(UiFeedback.entier(referenceField, "La référence de vente"));
            appState.setVenteSelectionnee(vente);
            actualiserVenteSelectionnee();
            afficher(vente);
        }, () -> {});
    }

    private void afficherVenteSelectionnee(Vente vente) {
        venteLabel.setText(vente == null
            ? "Aucune vente sélectionnée. Validez ou sélectionnez une vente."
            : "Vente n° " + vente.getId() + " · " + AffichageVente.statut(vente)
              + " · " + AffichageVente.montant(vente.getMontantTotal()));
    }

    @FXML
    private void handleGenererTicket() {
        UiFeedback.executer(() -> {
            Integer reference = UiFeedback.entierOptionnel(referenceField);
            Vente vente = venteSelectionnee();
            if (reference == null && vente == null) {
                throw new DonneeInvalideException("Indiquez une référence ou sélectionnez une vente.");
            }
            Vente detail = bilanService.detailVente(reference == null ? vente.getId() : reference);
            appState.setVenteSelectionnee(detail);
            actualiserVenteSelectionnee();
            afficher(detail);
            ticketService.reimprimerTicket(detail.getId());
            messageLabel.setText("Ticket affiché pour la vente n° " + detail.getId() + ".");
        }, () -> {});
    }

    private Vente venteSelectionnee() {
        return appState.getVenteSelectionnee() != null
            ? appState.getVenteSelectionnee()
            : appState.getDerniereVente();
    }

    private void afficher(Vente vente) {
        numeroLabel.setText(String.valueOf(vente.getId()));
        dateLabel.setText(AffichageVente.date(vente.getDateVente()));
        lignesLabel.setText(vente.getLignes().stream()
            .map(ligne -> (ligne.getNomProduit() == null
                ? "Produit n° " + ligne.getProduitId()
                : ligne.getNomProduit()) + " × " + ligne.getQuantite())
            .collect(Collectors.joining(" | ")));
        totalLabel.setText(AffichageVente.montant(vente.getMontantTotal()));
    }
}
