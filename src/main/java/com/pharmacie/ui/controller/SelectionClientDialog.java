package com.pharmacie.ui.controller;

import com.pharmacie.dto.ClientForm;
import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.exception.EchecOperationException;
import com.pharmacie.model.Client;
import com.pharmacie.service.ClientService;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.event.ActionEvent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

final class SelectionClientDialog extends Dialog<Client> {

    private final ClientService clientService;
    private final TableView<Client> resultats = new TableView<>();
    private final TextField recherche = new TextField();
    private final Label message = new Label();

    SelectionClientDialog(Window proprietaire, ClientService clientService, Client clientAssocie) {
        this.clientService = clientService;
        initialiserDialogue(this, proprietaire, "Associer un client");

        recherche.setId("rechercheClientField");
        recherche.setPromptText("Nom ou prénom");
        recherche.setAccessibleText("Nom ou prénom du client");
        recherche.setOnAction(event -> rechercher());
        HBox.setHgrow(recherche, Priority.ALWAYS);

        Button rechercher = new Button("Rechercher");
        rechercher.getStyleClass().add("secondary-button");
        rechercher.setOnAction(event -> rechercher());
        Button nouveauClient = new Button("Nouveau client");
        nouveauClient.getStyleClass().add("secondary-button");
        nouveauClient.setOnAction(event -> creerClient());

        resultats.setId("clientsVenteTable");
        resultats.getColumns().add(colonne("N°", 45, Client::getId));
        resultats.getColumns().add(colonne("Nom", 100, Client::getNom));
        resultats.getColumns().add(colonne("Prénom", 100, Client::getPrenom));
        resultats.getColumns().add(colonne("Téléphone", 108, Client::getTelephone));
        resultats.getColumns().add(colonne("E-mail", 155, Client::getEmail));
        resultats.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        resultats.setPrefHeight(230);
        resultats.setPlaceholder(new Label("Aucun client actif trouvé."));
        VBox.setVgrow(resultats, Priority.ALWAYS);
        message.setWrapText(true);
        message.getStyleClass().add("inline-message");
        getDialogPane().setContent(new VBox(10, new HBox(8, recherche, rechercher), resultats, nouveauClient, message));

        ButtonType associer = new ButtonType("Associer", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().setAll(annuler(), associer);
        Button boutonAssocier = (Button) getDialogPane().lookupButton(associer);
        boutonAssocier.getStyleClass().add("primary-button");
        boutonAssocier.disableProperty().bind(resultats.getSelectionModel().selectedItemProperty().isNull());
        boutonAssocier.setDefaultButton(false);
        setResultConverter(type -> type == associer ? resultats.getSelectionModel().getSelectedItem() : null);

        UiFeedback.executer(() -> afficher(rechercherClients("")), () -> {
            if (clientAssocie != null) {
                selectionner(clientAssocie.getId());
            }
        });
    }

    private void rechercher() {
        message.setText("");
        UiFeedback.executer(() -> afficher(rechercherClients(UiFeedback.texte(recherche))), () -> {});
    }

    private List<Client> rechercherClients(String texte) {
        return rechercherClients(clientService, texte);
    }

    static List<Client> rechercherClients(ClientService service, String texte) {
        List<Client> clients = service.rechercher(texte);
        if (clients == null) {
            throw new EchecOperationException("Impossible de rechercher les clients.");
        }
        return clients;
    }

    private void afficher(List<Client> clients) {
        resultats.getSelectionModel().clearSelection();
        resultats.getItems().setAll(clients.stream().filter(SelectionClientDialog::eligible).toList());
    }

    static boolean eligible(Client client) {
        return client.isActif() && client.getId() != null;
    }

    private void creerClient() {
        ouvrirCreation(getDialogPane().getScene().getWindow(), clientService)
            .ifPresent(this::afficherClientCree);
    }

    static Optional<Creation> ouvrirCreation(Window proprietaire, ClientService clientService) {
        Dialog<Creation> dialogue = new Dialog<>();
        initialiserDialogue(dialogue, proprietaire, "Nouveau client");
        GridPane champs = new GridPane();
        champs.setHgap(12);
        champs.setVgap(10);
        champs.getStyleClass().add("form-grid");
        TextField nom = champ(champs, 0, "Nom", "nouveauClientNom");
        TextField prenom = champ(champs, 1, "Prénom", "nouveauClientPrenom");
        TextField adresse = champ(champs, 2, "Adresse", "nouveauClientAdresse");
        TextField telephone = champ(champs, 3, "Téléphone", "nouveauClientTelephone");
        TextField email = champ(champs, 4, "E-mail", "nouveauClientEmail");
        TextField ordonnance = champ(champs, 5, "Ordonnance", "nouveauClientOrdonnance");
        dialogue.getDialogPane().setContent(champs);

        ButtonType creer = new ButtonType("Créer le client", ButtonBar.ButtonData.OK_DONE);
        dialogue.getDialogPane().getButtonTypes().setAll(annuler(), creer);
        Button boutonCreer = (Button) dialogue.getDialogPane().lookupButton(creer);
        boutonCreer.getStyleClass().add("primary-button");
        boutonCreer.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            UiFeedback.executer(() -> {
                ClientForm formulaire = new ClientForm(
                    UiFeedback.texte(nom), UiFeedback.texte(prenom), UiFeedback.texte(adresse),
                    UiFeedback.texte(telephone), UiFeedback.texte(email), true, UiFeedback.texte(ordonnance));
                if (formulaire.getNom().isEmpty() || formulaire.getPrenom().isEmpty()) {
                    throw new DonneeInvalideException("Le nom et le prénom sont obligatoires.");
                }
                Set<Integer> idsExistants = rechercherClients(clientService, formulaire.getNom()).stream()
                    .map(Client::getId).collect(Collectors.toSet());
                Client client = clientService.ajouter(formulaire);
                if (client == null) {
                    throw new EchecOperationException("La création du client a échoué.");
                }
                dialogue.setResult(new Creation(client, idsExistants));
                dialogue.close();
            }, () -> {});
        });
        return dialogue.showAndWait();
    }

    private void afficherClientCree(Creation creation) {
        Client client = creation.client();
        recherche.setText(client.getNom());
        message.setText("Client créé. Sélectionnez sa fiche pour l’associer à la vente.");
        resultats.getSelectionModel().clearSelection();
        resultats.getItems().clear();
        UiFeedback.executer(() -> {
            afficher(rechercherClients(client.getNom()));
            // Le service JDBC ne renvoie pas toujours l'identifiant après l'insertion.
            List<Client> candidats = resultats.getItems().stream()
                .filter(candidat -> correspond(candidat, creation)).toList();
            if (candidats.size() == 1) {
                selectionner(candidats.getFirst().getId());
            }
        }, () -> {});
    }

    private void selectionner(int id) {
        for (int index = 0; index < resultats.getItems().size(); index++) {
            if (resultats.getItems().get(index).getId() == id) {
                resultats.getSelectionModel().select(index);
                resultats.scrollTo(index);
                return;
            }
        }
    }

    static boolean correspond(Client candidat, Creation creation) {
        Client client = creation.client();
        if (client.getId() != null) {
            return client.getId().equals(candidat.getId());
        }
        return !creation.idsExistants().contains(candidat.getId())
            && Objects.equals(candidat.getNom(), client.getNom())
            && Objects.equals(candidat.getPrenom(), client.getPrenom())
            && Objects.equals(candidat.getAdresse(), client.getAdresse())
            && Objects.equals(candidat.getTelephone(), client.getTelephone())
            && Objects.equals(candidat.getEmail(), client.getEmail())
            && Objects.equals(candidat.getOrdonence(), client.getOrdonence());
    }

    private static void initialiserDialogue(Dialog<?> dialogue, Window proprietaire, String titre) {
        dialogue.initOwner(proprietaire);
        dialogue.setTitle(titre);
        dialogue.setResizable(true);
        dialogue.getDialogPane().getStylesheets().addAll(proprietaire.getScene().getStylesheets());
    }

    private static ButtonType annuler() {
        return new ButtonType("Annuler", ButtonBar.ButtonData.CANCEL_CLOSE);
    }

    private static TextField champ(GridPane grille, int ligne, String libelle, String id) {
        Label etiquette = new Label(libelle);
        TextField champ = new TextField();
        champ.setId(id);
        etiquette.setLabelFor(champ);
        grille.addRow(ligne, etiquette, champ);
        GridPane.setHgrow(champ, Priority.ALWAYS);
        return champ;
    }

    private static <T> TableColumn<Client, T> colonne(String titre, double largeur, Function<Client, T> valeur) {
        TableColumn<Client, T> colonne = new TableColumn<>(titre);
        colonne.setPrefWidth(largeur);
        colonne.setCellValueFactory(cellule -> new ReadOnlyObjectWrapper<>(valeur.apply(cellule.getValue())));
        return colonne;
    }

    record Creation(Client client, Set<Integer> idsExistants) {
    }
}
