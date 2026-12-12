package com.pharmacie.ui.controller;

import com.pharmacie.model.Panier;
import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.exception.VenteValideeSansTicketException;
import com.pharmacie.model.Client;
import com.pharmacie.model.Utilisateur;
import com.pharmacie.model.Vente;
import com.pharmacie.security.SessionManager;
import com.pharmacie.service.ClientService;
import com.pharmacie.service.TicketService;
import com.pharmacie.service.VenteService;
import com.pharmacie.ui.AppState;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TreeView;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

public class VentesController {

    private final VenteService venteService;
    private final TicketService ticketService;
    private final ClientService clientService;
    private final AppState appState;
    private final SessionManager sessionManager;

    @FXML private Label utilisateurLabel;
    @FXML private Label panierResumeLabel;
    @FXML private Label montantLabel;
    @FXML private Label resultatLabel;
    @FXML private Label ticketLabel;
    @FXML private TextField rechercheField;
    @FXML private TreeView<Object> arbreSelection;
    @FXML private TextField clientIdField;
    @FXML private TextField venteIdField;
    @FXML private TextField motifField;

    public VentesController(VenteService venteService,
                            TicketService ticketService,
                            ClientService clientService,
                            AppState appState,
                            SessionManager sessionManager) {
        this.venteService = venteService;
        this.ticketService = ticketService;
        this.clientService = clientService;
        this.appState = appState;
        this.sessionManager = sessionManager;
    }

    @FXML
    private void initialize() {
        Utilisateur utilisateur = sessionManager.getUtilisateurConnecte();
        utilisateurLabel.setText(utilisateur == null
            ? "Aucun utilisateur connecté."
            : "Vendeur : " + utilisateur.getPrenom() + " " + utilisateur.getNom());
        ticketLabel.setText("Aucun ticket généré.");
        actualiserPanier();

        ArbreSelection.configurer(
            arbreSelection,
            valeur -> valeur instanceof Vente vente
                ? "Vente n° " + vente.getId() + " — " + vente.getMontantTotal().toPlainString()
                : valeur instanceof Client client
                  ? client.getPrenom() + " " + client.getNom()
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
                List<Client> clients = clientService.rechercher(texte);
                ArbreSelection.remplir(
                    arbreSelection,
                    "Résultats",
                    List.of(
                        ArbreSelection.categorie(id == null ? "Ventes récentes" : "Vente recherchée", ventes),
                        ArbreSelection.categorie("Clients", clients)
                    )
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
            venteIdField.setText(String.valueOf(vente.getId()));
            appState.setVenteSelectionnee(vente);
            resultatLabel.setText("Vente n° " + vente.getId() + " sélectionnée pour annulation.");
        } else if (valeur instanceof Client client) {
            clientIdField.setText(String.valueOf(client.getId()));
            resultatLabel.setText("Client " + client.getPrenom() + " " + client.getNom()
                + " sélectionné pour la vente.");
        }
    }

    @FXML
    private void handleActualiserPanier() {
        actualiserPanier();
        resultatLabel.setText("Panier actualisé.");
    }

    @FXML
    private void handleValiderVente() {
        Utilisateur utilisateur = sessionManager.getUtilisateurConnecte();
        if (utilisateur == null) {
            UiFeedback.erreur(new DonneeInvalideException(
                "Connectez-vous avant de valider une vente."
            ));
            return;
        }
        if (appState.getPanier().getLignes().isEmpty()) {
            UiFeedback.erreur(new DonneeInvalideException("Le panier est vide."));
            return;
        }

        Integer clientId = UiFeedback.entierOptionnel(clientIdField);
        Panier panier = appState.getPanier();
        Vente vente;
        String erreurTicket = null;
        try {
            vente = venteService.validerVente(panier, utilisateur.getId(), clientId);
        } catch (VenteValideeSansTicketException exception) {
            vente = exception.getVente();
            erreurTicket = exception.getMessage();
        } catch (RuntimeException exception) {
            UiFeedback.erreur(exception);
            return;
        }

        appState.setDerniereVente(vente);
        appState.setVenteSelectionnee(vente);
        panier.vider();
        actualiserPanier();
        if (erreurTicket == null) {
            afficherTicket(vente);
            resultatLabel.setText("Vente validée. Le panier a été vidé.");
        } else {
            ticketLabel.setText("Ticket indisponible pour la vente n° " + vente.getId() + ".");
            resultatLabel.setText(erreurTicket);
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

        int venteId = UiFeedback.entier(venteIdField, "L'identifiant de la vente");
        String motif = UiFeedback.texte(motifField);
        UiFeedback.executer(
            () -> venteService.annulerVente(venteId, utilisateur.getId(), motif),
            () -> resultatLabel.setText("Vente n° " + venteId + " annulée.")
        );
    }

    @FXML
    private void handleGenererTicket() {
        Vente vente = appState.getDerniereVente();
        if (vente == null) {
            UiFeedback.erreur(new DonneeInvalideException(
                "Validez d'abord une vente pour générer un ticket."
            ));
            return;
        }

        UiFeedback.executer(
            () -> ticketService.reimprimerTicket(vente.getId()),
            () -> {
                afficherTicket(vente);
                resultatLabel.setText("Ticket affiché.");
            }
        );
    }

    private void actualiserPanier() {
        Panier panier = appState.getPanier();
        panierResumeLabel.setText(panier.getLignes().stream()
            .map(ligne -> ligne.getNom() + " × " + ligne.getQuantite())
            .collect(Collectors.joining(" | ", "[ ", " ]")));
        montantLabel.setText(panier.calculerTotal().toPlainString());
    }

    private void afficherTicket(Vente vente) {
        ticketLabel.setText("Ticket de la vente n° " + vente.getId()
            + " — " + vente.getDateVente()
            + " — " + vente.getLignes().size() + " ligne(s)"
            + " — total : " + vente.getMontantTotal().toPlainString());
    }
}
