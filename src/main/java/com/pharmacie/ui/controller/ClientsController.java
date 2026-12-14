package com.pharmacie.ui.controller;

import com.pharmacie.dto.ClientForm;
import com.pharmacie.exception.EchecOperationException;
import com.pharmacie.model.Client;
import com.pharmacie.model.Vente;
import com.pharmacie.service.ClientService;
import com.pharmacie.ui.AppState;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

import static com.pharmacie.ui.controller.SelectionClientDialog.rechercherClients;

public class ClientsController {

    private final ClientService clientService;
    private final AppState appState;
    private Client clientSelectionne;
    private boolean actualisation;

    @FXML private BorderPane clientsPage;
    @FXML private TableView<Client> clientsTable;
    @FXML private TableColumn<Client, Integer> idCol;
    @FXML private TableColumn<Client, String> nomCol;
    @FXML private TableColumn<Client, String> prenomCol;
    @FXML private TableColumn<Client, String> telephoneCol;
    @FXML private TableColumn<Client, String> emailCol;
    @FXML private TableColumn<Client, String> statutCol;
    @FXML private TextField rechercheField;
    @FXML private Label ficheLabel;
    @FXML private Label messageLabel;
    @FXML private TextField nomField;
    @FXML private TextField prenomField;
    @FXML private TextField adresseField;
    @FXML private TextField telephoneField;
    @FXML private TextField emailField;
    @FXML private TextField ordonanceField;
    @FXML private Button modifierButton;
    @FXML private Button statutButton;
    @FXML private Button supprimerButton;
    @FXML private Button historiqueButton;
    @FXML private ListView<Vente> historiqueList;

    public ClientsController(ClientService clientService, AppState appState) {
        this.clientService = clientService;
        this.appState = appState;
    }

    @FXML
    private void initialize() {
        idCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getId()));
        nomCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getNom()));
        prenomCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getPrenom()));
        telephoneCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getTelephone()));
        emailCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getEmail()));
        statutCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().isActif() ? "Actif" : "Inactif"));
        CellulesStock.texteComplet(nomCol);
        CellulesStock.texteComplet(emailCol);
        clientsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        clientsTable.getSelectionModel().selectedItemProperty().addListener((observable, ancien, client) -> {
            if (!actualisation && client != null) {
                remplirFormulaire(client);
            }
        });
        historiqueList.setCellFactory(liste -> new ListCell<>() {
            @Override
            protected void updateItem(Vente vente, boolean vide) {
                super.updateItem(vente, vide);
                setText(vide || vente == null ? null
                    : "Vente n° " + vente.getId() + " · " + AffichageVente.date(vente.getDateVente())
                        + " · " + AffichageVente.montant(vente.getMontantTotal())
                        + " · " + AffichageVente.statut(vente));
            }
        });
        historiqueList.getSelectionModel().selectedItemProperty().addListener((observable, ancien, vente) -> {
            if (vente != null) {
                appState.setVenteSelectionnee(vente);
            }
        });
        remplirFormulaire(null);
    }

    @FXML
    public void actualiser() {
        UiFeedback.executer(() -> {
            String recherche = UiFeedback.texte(rechercheField).toLowerCase(Locale.ROOT);
            List<Client> clients = rechercherClients(clientService, "").stream()
                .filter(c -> contient(c.getNom(), recherche) || contient(c.getPrenom(), recherche)
                    || contient(c.getTelephone(), recherche))
                .toList();
            actualisation = true;
            try {
                clientsTable.getSelectionModel().clearSelection();
                clientsTable.getItems().setAll(clients);
                clientsTable.sort();
                if (clientSelectionne != null) {
                    selectionner(clientSelectionne.getId());
                }
            } finally {
                actualisation = false;
            }
        }, () -> {});
    }

    @FXML
    public void handleAjouter() {
        SelectionClientDialog.ouvrirCreation(clientsPage.getScene().getWindow(), clientService).ifPresent(creation -> {
            remplirFormulaire(null);
            rechercheField.setText(creation.client().getNom());
            actualiser();
            var candidats = clientsTable.getItems().stream()
                .filter(c -> SelectionClientDialog.correspond(c, creation)).toList();
            if (candidats.size() == 1) {
                selectionner(candidats.getFirst().getId());
            }
            messageLabel.setText("Client créé.");
        });
    }

    @FXML
    private void handleModifier() {
        Client original = clientSelectionne;
        if (original == null) {
            return;
        }
        UiFeedback.executer(() -> {
            Client enregistre = clientService.modifier(original.getId(), new ClientForm(
                texteFormulaire(nomField, original, Client::getNom),
                texteFormulaire(prenomField, original, Client::getPrenom),
                texteFormulaire(adresseField, original, Client::getAdresse),
                texteFormulaire(telephoneField, original, Client::getTelephone),
                texteFormulaire(emailField, original, Client::getEmail),
                original.isActif(), texteFormulaire(ordonanceField, original, Client::getOrdonence)));
            remplirFormulaire(enregistre);
            messageLabel.setText("Client modifié.");
        }, this::actualiser);
    }

    @FXML
    private void handleChangerStatut() {
        Client client = clientSelectionne;
        if (client == null) {
            return;
        }
        UiFeedback.executer(() -> {
            if (client.isActif()) {
                clientService.desactiver(client.getId());
                client.setActif(false);
            } else {
                // La modification est l'opération existante qui peut réactiver une fiche.
                clientService.modifier(client.getId(), new ClientForm(client.getNom(), client.getPrenom(),
                    client.getAdresse(), client.getTelephone(), client.getEmail(), true, client.getOrdonence()));
                client.setActif(true);
            }
            afficherStatut();
            messageLabel.setText(client.isActif() ? "Client réactivé." : "Client désactivé.");
        }, this::actualiser);
    }

    @FXML
    private void handleSupprimer() {
        Client client = clientSelectionne;
        if (client == null) {
            return;
        }
        var confirmation = new Alert(Alert.AlertType.CONFIRMATION,
            "Supprimer la fiche de " + client.getPrenom() + " " + client.getNom() + " ?", ButtonType.CANCEL, ButtonType.OK);
        confirmation.initOwner(clientsTable.getScene().getWindow());
        confirmation.setHeaderText(null);
        ((Button) confirmation.getDialogPane().lookupButton(ButtonType.CANCEL)).setText("Annuler");
        ((Button) confirmation.getDialogPane().lookupButton(ButtonType.OK)).setText("Supprimer");
        if (confirmation.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            UiFeedback.executer(() -> {
                clientService.supprimer(client.getId());
                remplirFormulaire(null);
                messageLabel.setText("Client supprimé.");
            }, this::actualiser);
        }
    }

    @FXML
    private void handleHistoriqueVentes() {
        if (clientSelectionne == null) {
            return;
        }
        UiFeedback.executer(() -> {
            List<Vente> ventes = clientService.historiqueVentes(clientSelectionne.getId());
            if (ventes == null) {
                throw new EchecOperationException("Impossible de charger l’historique de ce client.");
            }
            historiqueList.getItems().setAll(ventes.stream()
                .sorted(Comparator.comparing(Vente::getDateVente).thenComparingInt(Vente::getId).reversed()).toList());
        }, () -> {});
    }

    private void remplirFormulaire(Client client) {
        clientSelectionne = client;
        nomField.setText(client == null ? "" : client.getNom());
        prenomField.setText(client == null ? "" : client.getPrenom());
        adresseField.setText(client == null ? "" : client.getAdresse());
        telephoneField.setText(client == null ? "" : client.getTelephone());
        emailField.setText(client == null ? "" : client.getEmail());
        ordonanceField.setText(client == null ? "" : client.getOrdonence());
        historiqueList.getItems().clear();
        messageLabel.setText("");
        afficherStatut();
    }

    private void afficherStatut() {
        boolean vide = clientSelectionne == null;
        ficheLabel.setText(vide ? "Fiche client" : "Client n° " + clientSelectionne.getId()
            + " · " + (clientSelectionne.isActif() ? "Actif" : "Inactif"));
        statutButton.setText(vide || clientSelectionne.isActif() ? "Désactiver" : "Réactiver");
        modifierButton.setDisable(vide);
        statutButton.setDisable(vide);
        supprimerButton.setDisable(vide);
        historiqueButton.setDisable(vide);
    }

    private void selectionner(int id) {
        for (int i = 0; i < clientsTable.getItems().size(); i++) {
            if (Objects.equals(clientsTable.getItems().get(i).getId(), id)) {
                clientsTable.getSelectionModel().select(i);
                return;
            }
        }
    }

    private static String texteFormulaire(TextField champ, Client original, Function<Client, String> valeur) {
        String ancienneValeur = valeur.apply(original);
        return Objects.toString(champ.getText(), "").equals(Objects.toString(ancienneValeur, ""))
            ? ancienneValeur : UiFeedback.texte(champ);
    }

    private static boolean contient(String valeur, String recherche) {
        return Objects.toString(valeur, "").toLowerCase(Locale.ROOT).contains(recherche);
    }
}
