package com.pharmacie.ui.controller;

import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.model.Vente;
import com.pharmacie.service.BilanService;
import com.pharmacie.service.TicketService;
import com.pharmacie.ui.AppState;
import javafx.fxml.FXML;
import javafx.scene.control.Label;

import java.util.stream.Collectors;

public class TicketsController {

    private final TicketService ticketService;
    private final BilanService bilanService;
    private final AppState appState;

    @FXML private Label venteLabel;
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
        if (vente == null || !String.valueOf(vente.getId()).equals(numeroLabel.getText())) {
            numeroLabel.setText("—");
            dateLabel.setText("—");
            lignesLabel.setText("—");
            totalLabel.setText("—");
            messageLabel.setText("");
        }
    }

    private void afficherVenteSelectionnee(Vente vente) {
        venteLabel.setText(vente == null
            ? "Aucune vente sélectionnée. Validez ou sélectionnez une vente."
            : "Vente n° " + vente.getId() + " — " + vente.getStatut()
              + " — " + vente.getMontantTotal().toPlainString());
    }

    @FXML
    private void handleGenererTicket() {
        Vente vente = venteSelectionnee();
        if (vente == null) {
            UiFeedback.erreur(new DonneeInvalideException(
                "Aucune vente sélectionnée. Validez ou sélectionnez une vente."
            ));
            return;
        }

        UiFeedback.executer(
            () -> {
                Vente detail = bilanService.detailVente(vente.getId());
                ticketService.genererTicket(vente.getId());
                afficherVenteSelectionnee(detail);
                afficher(detail);
            },
            () -> messageLabel.setText("Ticket généré pour la vente n° " + vente.getId() + ".")
        );
    }

    private Vente venteSelectionnee() {
        return appState.getVenteSelectionnee() != null
            ? appState.getVenteSelectionnee()
            : appState.getDerniereVente();
    }

    private void afficher(Vente vente) {
        numeroLabel.setText(String.valueOf(vente.getId()));
        dateLabel.setText(String.valueOf(vente.getDateVente()));
        lignesLabel.setText(vente.getLignes().stream()
            .map(ligne -> (ligne.getNomProduit() == null
                ? "Produit n° " + ligne.getProduitId()
                : ligne.getNomProduit()) + " × " + ligne.getQuantite())
            .collect(Collectors.joining(" | ")));
        totalLabel.setText(vente.getMontantTotal().toPlainString());
    }
}
