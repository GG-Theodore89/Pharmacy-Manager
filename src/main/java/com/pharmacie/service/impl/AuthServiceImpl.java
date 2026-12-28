package com.pharmacie.service.impl;

import com.pharmacie.config.DatabaseConnection;
import com.pharmacie.config.DatabaseInitializer;
import com.pharmacie.dao.AdminRecoveryDao;
import com.pharmacie.dao.UtilisateurDao;
import com.pharmacie.dto.NouvelUtilisateur;
import com.pharmacie.dto.ResultatSetupSecurite;
import com.pharmacie.exception.AuthentificationException;
import com.pharmacie.exception.AutorisationException;
import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.exception.EntiteIntrouvableException;
import com.pharmacie.exception.PharmacieException;
import com.pharmacie.exception.RegleMetierException;
import com.pharmacie.model.AdminRecovery;
import com.pharmacie.model.AdminSetupState;
import com.pharmacie.model.Role;
import com.pharmacie.model.Utilisateur;
import com.pharmacie.security.PasswordUtil;
import com.pharmacie.security.RecoveryCodeUtil;
import com.pharmacie.security.SessionManager;
import com.pharmacie.service.AuthService;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class AuthServiceImpl implements AuthService {

    private static final String ERREUR_AUTHENTIFICATION =
        "Nom d'utilisateur ou mot de passe incorrect.";
    private static final String ERREUR_CODE_RECUPERATION =
        "Code de récupération invalide.";
    private static final String ERREUR_RECUPERATION_VERROUILLEE =
        "Trop de tentatives échouées. Veuillez réessayer plus tard.";
    private static final String REGEX_USERNAME = "^[a-z0-9._@-]{3,50}$";
    private static final String REGEX_EMAIL =
        "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";

    private final UtilisateurDao utilisateurDAO;
    private final SessionManager sessionManager;
    private final DatabaseConnection databaseConnection;
    private final AdminRecoveryDao adminRecoveryDao;

    public AuthServiceImpl(UtilisateurDao utilisateurDAO,
                           SessionManager sessionManager,
                           DatabaseConnection databaseConnection,
                           AdminRecoveryDao adminRecoveryDao) {
        this.utilisateurDAO = Objects.requireNonNull(utilisateurDAO, "UtilisateurDao est obligatoire.");
        this.sessionManager = Objects.requireNonNull(sessionManager, "SessionManager est obligatoire.");
        this.databaseConnection = Objects.requireNonNull(
            databaseConnection, "DatabaseConnection est obligatoire.");
        this.adminRecoveryDao = Objects.requireNonNull(
            adminRecoveryDao, "AdminRecoveryDao est obligatoire.");
    }

    @Override
    public Utilisateur authentifier(String username, String motDePasse) {
        String usernameNormalise = normaliserUsername(username);
        if (usernameNormalise == null || usernameNormalise.isBlank()
            || motDePasse == null || motDePasse.isBlank()) {
            throw new AuthentificationException(ERREUR_AUTHENTIFICATION);
        }

        Utilisateur utilisateur = utilisateurDAO.trouverParUsername(usernameNormalise);

        if (utilisateur == null
            || !utilisateur.isActif()
            || !PasswordUtil.verify(motDePasse, utilisateur.getMotDePasseHash())) {
            throw new AuthentificationException(ERREUR_AUTHENTIFICATION);
        }

        sessionManager.ouvrirSession(utilisateur);
        return utilisateur;
    }

    @Override
    public void deconnecter() {
        sessionManager.fermerSession();
    }

    @Override
    public AdminSetupState getEtatConfigurationAdmin() {
        Utilisateur admin = exigerAdmin();
        return evaluerEtatConfiguration(admin, adminRecoveryDao.trouver());
    }

    @Override
    public ResultatSetupSecurite initialiserSecuriteAdmin(String motDePasseActuel,
                                                          String nouveauMotDePasse,
                                                          String confirmationMotDePasse) {
        Utilisateur sessionAdmin = exigerAdmin();

        return executerTransactionImmediate(connection -> {
            Utilisateur admin = exigerAdminPersiste(connection, sessionAdmin.getId());
            AdminRecovery recoveryExistante = adminRecoveryDao.trouver(connection);
            AdminSetupState etat = evaluerEtatConfiguration(admin, recoveryExistante);
            if (etat != AdminSetupState.PASSWORD_CHANGE_REQUIRED) {
                throw new RegleMetierException(
                    "Le changement de mot de passe initial a déjà été effectué."
                );
            }

            verifierMotDePasseActuel(admin, motDePasseActuel);
            validerNouveauMotDePasseAdmin(admin, nouveauMotDePasse, confirmationMotDePasse, true);

            String nouveauHashMdp = PasswordUtil.hash(nouveauMotDePasse);
            String nouveauCode = RecoveryCodeUtil.generer();
            String nouveauHashCode = RecoveryCodeUtil.hacher(nouveauCode);
            Instant maintenant = Instant.now();

            // Le mot de passe est changé, l'état passe explicitement à RECOVERY_CONFIRMATION_REQUIRED.
            Utilisateur modifie = new Utilisateur(
                admin.getId(),
                admin.getUsername(),
                admin.getNom(),
                admin.getPrenom(),
                admin.getAdresse(),
                admin.getEmail(),
                nouveauHashMdp,
                Role.ADMIN,
                false,
                true
            );
            utilisateurDAO.mettreAJour(modifie, connection);

            AdminRecovery recovery = new AdminRecovery(
                1,
                admin.getId(),
                nouveauHashCode,
                false,
                0,
                null,
                maintenant
            );
            adminRecoveryDao.enregistrerOuRemplacer(recovery, connection);

            return new ResultatSetupSecurite(
                modifie,
                nouveauCode,
                AdminSetupState.RECOVERY_CONFIRMATION_REQUIRED
            );
        }, resultat -> sessionManager.ouvrirSession(resultat.administrateur()));
    }

    @Override
    public ResultatSetupSecurite regenererCodeRecuperationEnAttente() {
        Utilisateur sessionAdmin = exigerAdmin();

        return executerTransactionImmediate(connection -> {
            Utilisateur admin = exigerAdminPersiste(connection, sessionAdmin.getId());
            AdminRecovery recoveryExistante = adminRecoveryDao.trouver(connection);
            AdminSetupState etat = evaluerEtatConfiguration(admin, recoveryExistante);
            if (etat != AdminSetupState.RECOVERY_CONFIRMATION_REQUIRED) {
                throw new RegleMetierException(
                    "Aucun code de récupération n'est en attente de confirmation."
                );
            }

            String nouveauCode = RecoveryCodeUtil.generer();
            String nouveauHashCode = RecoveryCodeUtil.hacher(nouveauCode);
            AdminRecovery recovery = new AdminRecovery(
                1,
                admin.getId(),
                nouveauHashCode,
                false,
                0,
                null,
                Instant.now()
            );
            adminRecoveryDao.enregistrerOuRemplacer(recovery, connection);

            return new ResultatSetupSecurite(
                admin,
                nouveauCode,
                AdminSetupState.RECOVERY_CONFIRMATION_REQUIRED
            );
        }, resultat -> sessionManager.ouvrirSession(resultat.administrateur()));
    }

    @Override
    public Utilisateur confirmerCodeRecuperationAdmin() {
        Utilisateur sessionAdmin = exigerAdmin();

        return executerTransactionImmediate(connection -> {
            Utilisateur admin = exigerAdminPersiste(connection, sessionAdmin.getId());
            AdminRecovery recovery = adminRecoveryDao.trouver(connection);
            if (admin.isDoitChangerMotDePasse()) {
                throw new RegleMetierException(
                    "Vous devez d'abord changer le mot de passe par défaut."
                );
            }
            if (recovery == null || recovery.getUtilisateurId() != admin.getId()) {
                throw new RegleMetierException(
                    "Aucun code de récupération n'a été généré."
                );
            }

            if (!recovery.isConfirme()) {
                adminRecoveryDao.marquerConfirme(connection, Instant.now());
            }
            return admin;
        }, sessionManager::ouvrirSession);
    }

    @Override
    public void verifierCodeRecuperationAdmin(String codeRecuperation) {
        AuthentificationException erreur = executerTransactionImmediate(connection -> {
            Utilisateur admin = utilisateurDAO.trouverAdmin(connection);
            AdminRecovery recovery = adminRecoveryDao.trouver(connection);
            Instant maintenant = Instant.now();

            if (!recoveryActivePourAdmin(admin, recovery)) {
                return new AuthentificationException(ERREUR_CODE_RECUPERATION);
            }
            if (recovery.estVerrouille(maintenant)) {
                return new AuthentificationException(ERREUR_RECUPERATION_VERROUILLEE);
            }
            if (!RecoveryCodeUtil.verifier(codeRecuperation, recovery.getRecoveryCodeHash())) {
                adminRecoveryDao.enregistrerEchecAtomique(
                    connection,
                    MAX_TENTATIVES_RECUPERATION,
                    maintenant,
                    maintenant.plus(Duration.ofMinutes(DUREE_VERROUILLAGE_MINUTES))
                );
                return new AuthentificationException(ERREUR_CODE_RECUPERATION);
            }

            // Ne pas invalider le code ici : réinitialise uniquement le compteur d'échecs.
            adminRecoveryDao.reinitialiserTentatives(connection, maintenant);
            return null;
        }, ignored -> {});

        if (erreur != null) {
            throw erreur;
        }
    }

    @Override
    public ResultatSetupSecurite reinitialiserMotDePasseAdminAvecCode(String codeRecuperation,
                                                                      String nouveauMotDePasse,
                                                                      String confirmationMotDePasse) {
        // Revalidation du code, du verrouillage, mise à jour du mot de passe et rotation du code
        // dans une UNIQUE transaction SQLite BEGIN IMMEDIATE.
        Object resultat = executerTransactionImmediate(connection -> {
            Utilisateur admin = utilisateurDAO.trouverAdmin(connection);
            AdminRecovery recovery = adminRecoveryDao.trouver(connection);
            Instant maintenant = Instant.now();

            if (!recoveryActivePourAdmin(admin, recovery)) {
                return new AuthentificationException(ERREUR_CODE_RECUPERATION);
            }
            if (recovery.estVerrouille(maintenant)) {
                return new AuthentificationException(ERREUR_RECUPERATION_VERROUILLEE);
            }
            if (!RecoveryCodeUtil.verifier(codeRecuperation, recovery.getRecoveryCodeHash())) {
                adminRecoveryDao.enregistrerEchecAtomique(
                    connection,
                    MAX_TENTATIVES_RECUPERATION,
                    maintenant,
                    maintenant.plus(Duration.ofMinutes(DUREE_VERROUILLAGE_MINUTES))
                );
                // Retourne l'exception au lieu de la lancer afin que le COMMIT persiste l'incrément.
                return new AuthentificationException(ERREUR_CODE_RECUPERATION);
            }

            // Validation du nouveau mot de passe : si invalide, l'exception déclenche ROLLBACK
            // (l'ancien mot de passe ET l'ancien code de récupération restent intacts).
            validerNouveauMotDePasseAdmin(admin, nouveauMotDePasse, confirmationMotDePasse, false);

            String nouveauHashMdp = PasswordUtil.hash(nouveauMotDePasse);
            String nouveauCode = RecoveryCodeUtil.generer();
            String nouveauHashCode = RecoveryCodeUtil.hacher(nouveauCode);

            Utilisateur modifie = new Utilisateur(
                admin.getId(),
                admin.getUsername(),
                admin.getNom(),
                admin.getPrenom(),
                admin.getAdresse(),
                admin.getEmail(),
                nouveauHashMdp,
                Role.ADMIN,
                false,
                true
            );
            utilisateurDAO.mettreAJour(modifie, connection);

            // L'ancien code est invalidé uniquement lorsque cette transaction réussit et est commitée.
            AdminRecovery nouvelleRecovery = new AdminRecovery(
                1,
                admin.getId(),
                nouveauHashCode,
                false,
                0,
                null,
                maintenant
            );
            adminRecoveryDao.enregistrerOuRemplacer(nouvelleRecovery, connection);

            return new ResultatSetupSecurite(
                modifie,
                nouveauCode,
                AdminSetupState.RECOVERY_CONFIRMATION_REQUIRED
            );
        }, res -> {
            if (res instanceof ResultatSetupSecurite setup) {
                sessionManager.ouvrirSession(setup.administrateur());
            }
        });

        if (resultat instanceof AuthentificationException erreur) {
            throw erreur;
        }
        return (ResultatSetupSecurite) resultat;
    }

    @Override
    public Utilisateur creerUtilisateur(NouvelUtilisateur u) {
        Utilisateur admin = exigerAdmin();
        exigerConfigurationComplete(admin);

        if (u == null) {
            throw new DonneeInvalideException("Les informations du compte sont obligatoires.");
        }

        String username = validerEtNormaliserUsername(u.getUsername());
        validerMotDePasse(u.getMotDePasse());
        String email = validerEtNormaliserEmailOptionnel(u.getEmail());

        if (utilisateurDAO.trouverParUsername(username) != null) {
            throw new RegleMetierException("Ce nom d'utilisateur est déjà utilisé.");
        }
        if (email != null && utilisateurDAO.trouverParEmail(email) != null) {
            throw new RegleMetierException("Cette adresse e-mail est déjà utilisée.");
        }

        String hash = PasswordUtil.hash(u.getMotDePasse());

        // Un nouveau compte créé par l'administrateur reçoit toujours le rôle USER.
        Utilisateur utilisateur = new Utilisateur(
            0,
            username,
            nettoyer(u.getNom()),
            nettoyer(u.getPrenom()),
            nettoyerOptionnel(u.getAdresse()),
            email,
            hash,
            Role.USER,
            false,
            u.isActif()
        );

        utilisateurDAO.enregistrer(utilisateur);
        return utilisateur;
    }

    @Override
    public Utilisateur changerUsernameAdmin(String nouveauUsername, String motDePasseActuel) {
        Utilisateur admin = exigerAdmin();
        exigerConfigurationComplete(admin);
        verifierMotDePasseActuel(admin, motDePasseActuel);

        String usernameNormalise = validerEtNormaliserUsername(nouveauUsername);
        if (!usernameNormalise.equalsIgnoreCase(admin.getUsername())
            && utilisateurDAO.trouverParUsername(usernameNormalise) != null) {
            throw new RegleMetierException("Ce nom d'utilisateur est déjà utilisé.");
        }

        Utilisateur modifie = new Utilisateur(
            admin.getId(),
            usernameNormalise,
            admin.getNom(),
            admin.getPrenom(),
            admin.getAdresse(),
            admin.getEmail(),
            admin.getMotDePasseHash(),
            Role.ADMIN,
            false,
            true
        );

        utilisateurDAO.mettreAJour(modifie);
        sessionManager.ouvrirSession(modifie);
        return modifie;
    }

    @Override
    public Utilisateur changerMotDePasseAdmin(String motDePasseActuel,
                                              String nouveauMotDePasse,
                                              String confirmationMotDePasse) {
        Utilisateur admin = exigerAdmin();
        AdminSetupState etat = evaluerEtatConfiguration(admin, adminRecoveryDao.trouver());
        if (etat == AdminSetupState.PASSWORD_CHANGE_REQUIRED) {
            throw new RegleMetierException(
                "Veuillez compléter la configuration initiale de sécurité pour générer votre code de récupération."
            );
        }
        if (etat == AdminSetupState.RECOVERY_CONFIRMATION_REQUIRED) {
            throw new RegleMetierException(
                "Veuillez d'abord confirmer la sauvegarde de votre code de récupération."
            );
        }

        verifierMotDePasseActuel(admin, motDePasseActuel);
        validerNouveauMotDePasseAdmin(admin, nouveauMotDePasse, confirmationMotDePasse, false);

        String nouveauHash = PasswordUtil.hash(nouveauMotDePasse);

        Utilisateur modifie = new Utilisateur(
            admin.getId(),
            admin.getUsername(),
            admin.getNom(),
            admin.getPrenom(),
            admin.getAdresse(),
            admin.getEmail(),
            nouveauHash,
            Role.ADMIN,
            false,
            true
        );

        utilisateurDAO.mettreAJour(modifie);
        sessionManager.ouvrirSession(modifie);
        return modifie;
    }

    @Override
    public List<Utilisateur> listerUtilisateurs() {
        Utilisateur admin = exigerAdmin();
        exigerConfigurationComplete(admin);
        return utilisateurDAO.listerTous();
    }

    @Override
    public void modifierRole(int utilisateurId, Role nouveauRole) {
        Utilisateur admin = exigerAdmin();
        exigerConfigurationComplete(admin);

        if (nouveauRole == null) {
            throw new DonneeInvalideException("Le rôle est obligatoire.");
        }

        Utilisateur cible = utilisateurDAO.trouverParId(utilisateurId);
        if (cible == null) {
            throw new EntiteIntrouvableException("Utilisateur introuvable : id=" + utilisateurId);
        }

        if (cible.getRole() == Role.ADMIN && nouveauRole != Role.ADMIN) {
            throw new RegleMetierException(
                "Le compte administrateur ne peut pas être rétrogradé."
            );
        }
        if (cible.getRole() != Role.ADMIN && nouveauRole == Role.ADMIN) {
            throw new RegleMetierException(
                "Un utilisateur ne peut pas être promu administrateur."
            );
        }
    }

    @Override
    public void supprimerUtilisateur(int utilisateurId) {
        Utilisateur admin = exigerAdmin();
        exigerConfigurationComplete(admin);

        Utilisateur cible = utilisateurDAO.trouverParId(utilisateurId);
        if (cible == null) {
            throw new EntiteIntrouvableException("Utilisateur introuvable : id=" + utilisateurId);
        }

        if (cible.getRole() == Role.ADMIN || Objects.equals(cible.getId(), admin.getId())) {
            throw new RegleMetierException(
                "Le compte administrateur ne peut pas être supprimé."
            );
        }

        utilisateurDAO.supprimer(utilisateurId);
    }

    private AdminSetupState evaluerEtatConfiguration(Utilisateur admin, AdminRecovery recovery) {
        if (admin.isDoitChangerMotDePasse()) {
            return AdminSetupState.PASSWORD_CHANGE_REQUIRED;
        }
        if (recovery == null || recovery.getUtilisateurId() != admin.getId() || !recovery.isConfirme()) {
            return AdminSetupState.RECOVERY_CONFIRMATION_REQUIRED;
        }
        return AdminSetupState.COMPLETE;
    }

    private boolean recoveryActivePourAdmin(Utilisateur admin, AdminRecovery recovery) {
        return admin != null
            && admin.isActif()
            && admin.getRole() == Role.ADMIN
            && !admin.isDoitChangerMotDePasse()
            && recovery != null
            && recovery.getUtilisateurId() == admin.getId()
            && recovery.isConfirme();
    }

    private Utilisateur exigerAdmin() {
        Utilisateur sessionUser = sessionManager.getUtilisateurConnecte();
        if (sessionUser == null || sessionUser.getId() == null) {
            throw new AutorisationException("Authentification requise.");
        }

        Utilisateur persiste = utilisateurDAO.trouverParId(sessionUser.getId());
        if (persiste == null || !persiste.isActif()) {
            sessionManager.fermerSession();
            throw new AutorisationException("Session invalide ou compte désactivé.");
        }

        if (persiste.getRole() != Role.ADMIN) {
            throw new AutorisationException("Action réservée à l'administrateur.");
        }
        return persiste;
    }

    private Utilisateur exigerAdminPersiste(Connection connection, int adminId) {
        Utilisateur admin = utilisateurDAO.trouverAdmin(connection);
        if (admin == null || !admin.isActif() || !Objects.equals(admin.getId(), adminId)) {
            sessionManager.fermerSession();
            throw new AutorisationException("Session invalide ou action réservée à l'administrateur.");
        }
        return admin;
    }

    private void exigerConfigurationComplete(Utilisateur admin) {
        AdminSetupState etat = evaluerEtatConfiguration(admin, adminRecoveryDao.trouver());
        if (etat == AdminSetupState.PASSWORD_CHANGE_REQUIRED) {
            throw new RegleMetierException(
                "Vous devez d'abord changer le mot de passe par défaut de l'administrateur."
            );
        }
        if (etat == AdminSetupState.RECOVERY_CONFIRMATION_REQUIRED) {
            throw new RegleMetierException(
                "Vous devez d'abord confirmer la sauvegarde de votre code de récupération."
            );
        }
    }

    private void verifierMotDePasseActuel(Utilisateur admin, String motDePasseActuel) {
        if (motDePasseActuel == null || motDePasseActuel.isBlank()
            || !PasswordUtil.verify(motDePasseActuel, admin.getMotDePasseHash())) {
            throw new AuthentificationException("Mot de passe actuel incorrect.");
        }
    }

    private void validerNouveauMotDePasseAdmin(Utilisateur admin,
                                               String nouveauMotDePasse,
                                               String confirmationMotDePasse,
                                               boolean setupInitial) {
        validerMotDePasse(nouveauMotDePasse);
        if (!nouveauMotDePasse.equals(confirmationMotDePasse)) {
            throw new DonneeInvalideException(
                "La confirmation du mot de passe ne correspond pas."
            );
        }
        if (PasswordUtil.verify(nouveauMotDePasse, admin.getMotDePasseHash())
            || (setupInitial
                && DatabaseInitializer.DEFAULT_ADMIN_PASSWORD.equals(nouveauMotDePasse))) {
            throw new DonneeInvalideException(
                "Le nouveau mot de passe doit être différent du mot de passe actuel."
            );
        }
    }

    @FunctionalInterface
    private interface ActionTransaction<T> {
        T executer(Connection connection) throws SQLException;
    }

    private <T> T executerTransactionImmediate(ActionTransaction<T> action,
                                              java.util.function.Consumer<T> apresCommit) {
        try (Connection connection = databaseConnection.getConnection()) {
            try (Statement stmt = connection.createStatement()) {
                stmt.execute("BEGIN IMMEDIATE");
            }

            T resultat;
            try {
                resultat = action.executer(connection);
                try (Statement stmt = connection.createStatement()) {
                    stmt.execute("COMMIT");
                }
            } catch (SQLException | RuntimeException exception) {
                try (Statement stmt = connection.createStatement()) {
                    stmt.execute("ROLLBACK");
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }
                throw exception;
            }

            apresCommit.accept(resultat);
            return resultat;
        } catch (SQLException exception) {
            throw new PharmacieException(
                "Erreur transactionnelle lors de l'opération de sécurité.", exception);
        }
    }

    private String normaliserUsername(String username) {
        return username == null ? null : username.trim().toLowerCase(Locale.ROOT);
    }

    private String validerEtNormaliserUsername(String username) {
        String normalise = normaliserUsername(username);
        if (normalise == null || normalise.isBlank()) {
            throw new DonneeInvalideException("Le nom d'utilisateur est obligatoire.");
        }
        if (!normalise.matches(REGEX_USERNAME)) {
            throw new DonneeInvalideException(
                "Le nom d'utilisateur doit contenir entre 3 et 50 caractères "
                    + "(lettres, chiffres, '.', '_', '-', '@')."
            );
        }
        return normalise;
    }

    private void validerMotDePasse(String motDePasse) {
        if (motDePasse == null || motDePasse.isBlank()) {
            throw new DonneeInvalideException("Le mot de passe est obligatoire.");
        }
        if (motDePasse.length() < LONGUEUR_MINIMALE_MOT_DE_PASSE) {
            throw new DonneeInvalideException(
                "Le mot de passe doit contenir au moins "
                    + LONGUEUR_MINIMALE_MOT_DE_PASSE + " caractères."
            );
        }
    }

    private String validerEtNormaliserEmailOptionnel(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        String normalise = email.trim().toLowerCase(Locale.ROOT);
        if (!normalise.matches(REGEX_EMAIL)) {
            throw new DonneeInvalideException("L'adresse e-mail n'est pas valide.");
        }
        return normalise;
    }

    private String nettoyer(String valeur) {
        return valeur == null ? "" : valeur.trim();
    }

    private String nettoyerOptionnel(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        return valeur.trim();
    }
}
