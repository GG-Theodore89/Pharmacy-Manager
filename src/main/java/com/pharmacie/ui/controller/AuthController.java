package com.pharmacie.ui.controller;

import com.pharmacie.dto.ResultatSetupSecurite;
import com.pharmacie.exception.PharmacieException;
import com.pharmacie.model.AdminSetupState;
import com.pharmacie.model.Utilisateur;
import com.pharmacie.service.AuthService;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.VBox;

public class AuthController {

    private final AuthService authService;
    private final Runnable onLoginSuccess;

    // Code conservé uniquement en mémoire le temps de la réinitialisation en deux étapes.
    private String codeRecuperationVerifie;

    @FXML private VBox connexionPane;
    @FXML private TextField connexionUsernameField;
    @FXML private PasswordField connexionMotDePasseField;
    @FXML private Label connexionErreurLabel;

    @FXML private VBox changementMotDePassePane;
    @FXML private PasswordField mdpActuelField;
    @FXML private PasswordField nouveauMdpField;
    @FXML private Label nouveauMdpSuggestionLabel;
    @FXML private PasswordField confirmationMdpField;
    @FXML private Label changementMdpErreurLabel;

    @FXML private VBox confirmationCodePane;
    @FXML private Label confirmationCodeTitreLabel;
    @FXML private TextField codeRecuperationAfficheField;
    @FXML private Label copieCodeFeedbackLabel;
    @FXML private CheckBox confirmationSauvegardeCheckBox;
    @FXML private Label confirmationCodeErreurLabel;
    @FXML private Button terminerSetupButton;

    @FXML private VBox saisieCodeRecuperationPane;
    @FXML private TextField codeRecuperationInputField;
    @FXML private Label verificationCodeErreurLabel;

    @FXML private VBox nouveauMdpRecuperationPane;
    @FXML private PasswordField resetNouveauMdpField;
    @FXML private Label resetMdpSuggestionLabel;
    @FXML private PasswordField resetConfirmationMdpField;
    @FXML private Label resetMdpErreurLabel;

    // The FXMLLoader must use a controller factory to supply AuthService.
    public AuthController(AuthService authService, Runnable onLoginSuccess) {
        this.authService = authService;
        this.onLoginSuccess = onLoginSuccess;
    }

    @FXML
    private void initialize() {
        nouveauMdpField.textProperty().addListener(
            (observable, ancien, valeur) -> UiFeedback.suggestionMotDePasse(
                nouveauMdpSuggestionLabel, valeur
            )
        );
        resetNouveauMdpField.textProperty().addListener(
            (observable, ancien, valeur) -> UiFeedback.suggestionMotDePasse(
                resetMdpSuggestionLabel, valeur
            )
        );
        terminerSetupButton.disableProperty().bind(
            confirmationSauvegardeCheckBox.selectedProperty().not()
        );
        afficherPanneau(connexionPane);
    }

    @FXML
    private void handleConnexion() {
        connexionErreurLabel.setText("");

        String username = connexionUsernameField.getText();
        String motDePasse = connexionMotDePasseField.getText();

        try {
            Utilisateur utilisateur = authService.authentifier(username, motDePasse);
            connexionMotDePasseField.clear();

            if (utilisateur.isAdmin()) {
                AdminSetupState etat = authService.getEtatConfigurationAdmin();
                if (etat == AdminSetupState.PASSWORD_CHANGE_REQUIRED) {
                    effacerChampsChangementMotDePasse();
                    afficherPanneau(changementMotDePassePane);
                    return;
                }
                if (etat == AdminSetupState.RECOVERY_CONFIRMATION_REQUIRED) {
                    // Aucun code en clair n'est conservé en base : on en génère un nouveau à confirmer.
                    ResultatSetupSecurite resultat = authService.regenererCodeRecuperationEnAttente();
                    afficherConfirmationCode(
                        "Confirmation du code de récupération",
                        resultat.codeRecuperationEnClair()
                    );
                    return;
                }
            }

            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Connexion réussie");
            alert.setHeaderText(null);
            alert.setContentText("Bienvenue " + utilisateur.getNomAffichage() + " !");
            alert.showAndWait();
            onLoginSuccess.run();

        } catch (PharmacieException e) {
            connexionErreurLabel.setText(e.getMessage());
        }
    }

    @FXML
    private void handleChangementMotDePasseObligatoire() {
        changementMdpErreurLabel.setText("");

        try {
            ResultatSetupSecurite resultat = authService.initialiserSecuriteAdmin(
                mdpActuelField.getText(),
                nouveauMdpField.getText(),
                confirmationMdpField.getText()
            );

            effacerChampsChangementMotDePasse();
            afficherConfirmationCode(
                "Sauvegardez votre code de récupération",
                resultat.codeRecuperationEnClair()
            );

        } catch (PharmacieException e) {
            changementMdpErreurLabel.setText(e.getMessage());
        }
    }

    @FXML
    private void handleCopierCodeRecuperation() {
        String code = codeRecuperationAfficheField.getText();
        if (code == null || code.isBlank()) {
            return;
        }
        ClipboardContent content = new ClipboardContent();
        content.putString(code);
        Clipboard.getSystemClipboard().setContent(content);
        copieCodeFeedbackLabel.setText("Code copié dans le presse-papiers.");
        copieCodeFeedbackLabel.setVisible(true);
        copieCodeFeedbackLabel.setManaged(true);
    }

    @FXML
    private void handleConfirmerCodeRecuperation() {
        confirmationCodeErreurLabel.setText("");

        if (!confirmationSauvegardeCheckBox.isSelected()) {
            confirmationCodeErreurLabel.setText(
                "Veuillez confirmer que vous avez sauvegardé ce code."
            );
            return;
        }

        try {
            Utilisateur admin = authService.confirmerCodeRecuperationAdmin();
            codeRecuperationAfficheField.clear();
            confirmationSauvegardeCheckBox.setSelected(false);

            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Configuration terminée");
            alert.setHeaderText(null);
            alert.setContentText(
                "Configuration de sécurité terminée. Bienvenue " + admin.getNomAffichage() + " !"
            );
            alert.showAndWait();
            onLoginSuccess.run();

        } catch (PharmacieException e) {
            confirmationCodeErreurLabel.setText(e.getMessage());
        }
    }

    @FXML
    private void handleOuvrirRecuperation() {
        codeRecuperationVerifie = null;
        codeRecuperationInputField.clear();
        verificationCodeErreurLabel.setText("");
        afficherPanneau(saisieCodeRecuperationPane);
    }

    @FXML
    private void handleVerifierCodeRecuperation() {
        verificationCodeErreurLabel.setText("");
        String code = codeRecuperationInputField.getText();

        try {
            authService.verifierCodeRecuperationAdmin(code);
            codeRecuperationVerifie = code;
            codeRecuperationInputField.clear();
            effacerChampsResetMotDePasse();
            afficherPanneau(nouveauMdpRecuperationPane);
        } catch (PharmacieException e) {
            verificationCodeErreurLabel.setText(e.getMessage());
        }
    }

    @FXML
    private void handleReinitialiserMotDePasse() {
        resetMdpErreurLabel.setText("");

        try {
            ResultatSetupSecurite resultat = authService.reinitialiserMotDePasseAdminAvecCode(
                codeRecuperationVerifie,
                resetNouveauMdpField.getText(),
                resetConfirmationMdpField.getText()
            );

            codeRecuperationVerifie = null;
            effacerChampsResetMotDePasse();
            afficherConfirmationCode(
                "Nouveau code de récupération",
                resultat.codeRecuperationEnClair()
            );

        } catch (PharmacieException e) {
            resetMdpErreurLabel.setText(e.getMessage());
        }
    }

    @FXML
    private void handleAnnulerChangementMotDePasse() {
        codeRecuperationVerifie = null;
        codeRecuperationAfficheField.clear();
        confirmationSauvegardeCheckBox.setSelected(false);
        authService.deconnecter();
        effacerChampsChangementMotDePasse();
        effacerChampsResetMotDePasse();
        afficherPanneau(connexionPane);
    }

    @FXML
    private void handleRetourConnexion() {
        codeRecuperationVerifie = null;
        codeRecuperationInputField.clear();
        verificationCodeErreurLabel.setText("");
        effacerChampsResetMotDePasse();
        afficherPanneau(connexionPane);
    }

    private void afficherConfirmationCode(String titre, String code) {
        confirmationCodeTitreLabel.setText(titre);
        codeRecuperationAfficheField.setText(code);
        confirmationSauvegardeCheckBox.setSelected(false);
        confirmationCodeErreurLabel.setText("");
        copieCodeFeedbackLabel.setText("");
        copieCodeFeedbackLabel.setVisible(false);
        copieCodeFeedbackLabel.setManaged(false);
        afficherPanneau(confirmationCodePane);
    }

    private void afficherPanneau(VBox cible) {
        VBox[] panneaux = {
            connexionPane,
            changementMotDePassePane,
            confirmationCodePane,
            saisieCodeRecuperationPane,
            nouveauMdpRecuperationPane
        };
        for (VBox panneau : panneaux) {
            boolean visible = panneau == cible;
            panneau.setVisible(visible);
            panneau.setManaged(visible);
        }
    }

    private void effacerChampsChangementMotDePasse() {
        mdpActuelField.clear();
        nouveauMdpField.clear();
        confirmationMdpField.clear();
        changementMdpErreurLabel.setText("");
        UiFeedback.suggestionMotDePasse(nouveauMdpSuggestionLabel, "");
    }

    private void effacerChampsResetMotDePasse() {
        resetNouveauMdpField.clear();
        resetConfirmationMdpField.clear();
        resetMdpErreurLabel.setText("");
        UiFeedback.suggestionMotDePasse(resetMdpSuggestionLabel, "");
    }
}
