package com.pharmacie.ui.controller;

import com.pharmacie.dto.NouvelUtilisateur;
import com.pharmacie.model.Utilisateur;
import com.pharmacie.security.SessionManager;
import com.pharmacie.service.AuthService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

public class CompteController {

    private final AuthService authService;
    private final SessionManager sessionManager;
    private final Runnable onLogout;

    @FXML private Label sessionLabel;
    @FXML private Label usernameCompteLabel;
    @FXML private Label roleCompteLabel;
    @FXML private Label nomCompteLabel;
    @FXML private Label prenomCompteLabel;
    @FXML private Label emailCompteLabel;
    @FXML private Label adresseCompteLabel;
    @FXML private Label statutCompteLabel;

    @FXML private VBox adminSection;

    @FXML private TextField nouveauUsernameAdminField;
    @FXML private PasswordField mdpPourUsernameField;
    @FXML private Label messageUsernameAdminLabel;

    @FXML private PasswordField mdpActuelAdminField;
    @FXML private PasswordField nouveauMdpAdminField;
    @FXML private Label nouveauMdpAdminSuggestionLabel;
    @FXML private PasswordField confirmationMdpAdminField;
    @FXML private Label messageMdpAdminLabel;

    @FXML private TextField usernameField;
    @FXML private PasswordField motDePasseField;
    @FXML private Label motDePasseSuggestionLabel;
    @FXML private TextField nomField;
    @FXML private TextField prenomField;
    @FXML private TextField emailField;
    @FXML private TextField adresseField;
    @FXML private Label messageLabel;

    @FXML private TableView<Utilisateur> utilisateursTable;
    @FXML private TableColumn<Utilisateur, String> colId;
    @FXML private TableColumn<Utilisateur, String> colUsername;
    @FXML private TableColumn<Utilisateur, String> colNom;
    @FXML private TableColumn<Utilisateur, String> colPrenom;
    @FXML private TableColumn<Utilisateur, String> colEmail;
    @FXML private TableColumn<Utilisateur, String> colRole;
    @FXML private TableColumn<Utilisateur, String> colStatut;

    public CompteController(AuthService authService,
                            SessionManager sessionManager,
                            Runnable onLogout) {
        this.authService = authService;
        this.sessionManager = sessionManager;
        this.onLogout = onLogout;
    }

    @FXML
    private void initialize() {
        configurerTableau();
        rafraichirProfil();

        boolean estAdmin = sessionManager.estAdmin();
        adminSection.setVisible(estAdmin);
        adminSection.setManaged(estAdmin);

        if (estAdmin) {
            rafraichirListeUtilisateurs();
        }

        motDePasseField.textProperty().addListener(
            (observable, ancien, valeur) -> UiFeedback.suggestionMotDePasse(
                motDePasseSuggestionLabel, valeur
            )
        );
        nouveauMdpAdminField.textProperty().addListener(
            (observable, ancien, valeur) -> UiFeedback.suggestionMotDePasse(
                nouveauMdpAdminSuggestionLabel, valeur
            )
        );
    }

    @FXML
    private void handleChangerUsernameAdmin() {
        messageUsernameAdminLabel.setText("");
        String nouveauUsername = UiFeedback.texte(nouveauUsernameAdminField);
        String motDePasseActuel = mdpPourUsernameField.getText();

        UiFeedback.executer(
            () -> authService.changerUsernameAdmin(nouveauUsername, motDePasseActuel),
            () -> {
                rafraichirProfil();
                rafraichirListeUtilisateurs();
                nouveauUsernameAdminField.clear();
                mdpPourUsernameField.clear();
                messageUsernameAdminLabel.setText(
                    "Nom d'utilisateur administrateur mis à jour : "
                        + sessionManager.getUtilisateurConnecte().getUsername() + "."
                );
            }
        );
    }

    @FXML
    private void handleChangerMotDePasseAdmin() {
        messageMdpAdminLabel.setText("");
        UiFeedback.executer(
            () -> authService.changerMotDePasseAdmin(
                mdpActuelAdminField.getText(),
                nouveauMdpAdminField.getText(),
                confirmationMdpAdminField.getText()
            ),
            () -> {
                mdpActuelAdminField.clear();
                nouveauMdpAdminField.clear();
                confirmationMdpAdminField.clear();
                UiFeedback.suggestionMotDePasse(nouveauMdpAdminSuggestionLabel, "");
                messageMdpAdminLabel.setText("Mot de passe administrateur mis à jour.");
            }
        );
    }

    @FXML
    private void handleCreerUtilisateur() {
        messageLabel.setText("");
        NouvelUtilisateur nouvelUtilisateur = new NouvelUtilisateur(
            UiFeedback.texte(usernameField),
            UiFeedback.texte(nomField),
            UiFeedback.texte(prenomField),
            UiFeedback.texte(adresseField),
            UiFeedback.texte(emailField),
            motDePasseField.getText()
        );

        UiFeedback.executer(
            () -> {
                Utilisateur cree = authService.creerUtilisateur(nouvelUtilisateur);
                messageLabel.setText(
                    "Compte utilisateur créé pour '" + cree.getUsername() + "' (rôle USER)."
                );
                effacerChamps();
                rafraichirListeUtilisateurs();
            },
            () -> {}
        );
    }

    @FXML
    private void handleDeconnexion() {
        authService.deconnecter();
        onLogout.run();
    }

    @FXML
    private void handleEffacer() {
        effacerChamps();
        messageLabel.setText("");
    }

    private void configurerTableau() {
        colId.setCellValueFactory(cell -> new SimpleStringProperty(
            cell.getValue().getId() == null ? "" : String.valueOf(cell.getValue().getId())));
        colUsername.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getUsername()));
        colNom.setCellValueFactory(cell -> new SimpleStringProperty(valeurOuTiret(cell.getValue().getNom())));
        colPrenom.setCellValueFactory(cell -> new SimpleStringProperty(valeurOuTiret(cell.getValue().getPrenom())));
        colEmail.setCellValueFactory(cell -> new SimpleStringProperty(valeurOuTiret(cell.getValue().getEmail())));
        colRole.setCellValueFactory(cell -> new SimpleStringProperty(
            cell.getValue().isAdmin() ? "Administrateur" : "Utilisateur"));
        colStatut.setCellValueFactory(cell -> new SimpleStringProperty(
            cell.getValue().isActif() ? "Actif" : "Inactif"));
    }

    private void rafraichirProfil() {
        Utilisateur utilisateur = sessionManager.getUtilisateurConnecte();
        sessionLabel.setText(utilisateur == null ? "Aucun utilisateur connecté." : "Votre profil");
        if (utilisateur != null) {
            usernameCompteLabel.setText(utilisateur.getUsername());
            roleCompteLabel.setText(utilisateur.isAdmin() ? "Administrateur (ADMIN)" : "Utilisateur (USER)");
            nomCompteLabel.setText(valeurOuTiret(utilisateur.getNom()));
            prenomCompteLabel.setText(valeurOuTiret(utilisateur.getPrenom()));
            String email = utilisateur.getEmail();
            emailCompteLabel.setText(email == null || email.isBlank() ? "Non renseigné" : email);
            String adresse = utilisateur.getAdresse();
            adresseCompteLabel.setText(adresse == null || adresse.isBlank() ? "Non renseignée" : adresse);
            statutCompteLabel.setText(utilisateur.isActif() ? "Actif" : "Inactif");
        }
    }

    private void rafraichirListeUtilisateurs() {
        utilisateursTable.setItems(
            FXCollections.observableArrayList(authService.listerUtilisateurs())
        );
    }

    private void effacerChamps() {
        usernameField.clear();
        motDePasseField.clear();
        nomField.clear();
        prenomField.clear();
        emailField.clear();
        adresseField.clear();
        UiFeedback.suggestionMotDePasse(motDePasseSuggestionLabel, "");
    }

    private String valeurOuTiret(String valeur) {
        return valeur == null || valeur.isBlank() ? "—" : valeur;
    }
}
