package com.pharmacie.service.impl;

import com.pharmacie.config.DatabaseConnection;
import com.pharmacie.config.DatabaseInitializer;
import com.pharmacie.dao.AdminRecoveryDao;
import com.pharmacie.dao.UtilisateurDao;
import com.pharmacie.dao.jdbc.AdminRecoveryDaoJdbc;
import com.pharmacie.dao.jdbc.UtilisateurDaoJdbc;
import com.pharmacie.dto.NouvelUtilisateur;
import com.pharmacie.dto.ResultatSetupSecurite;
import com.pharmacie.exception.AuthentificationException;
import com.pharmacie.exception.AutorisationException;
import com.pharmacie.exception.DonneeInvalideException;
import com.pharmacie.exception.PharmacieException;
import com.pharmacie.exception.RegleMetierException;
import com.pharmacie.model.AdminSetupState;
import com.pharmacie.model.Role;
import com.pharmacie.model.Utilisateur;
import com.pharmacie.security.PasswordUtil;
import com.pharmacie.security.SessionManager;
import com.pharmacie.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AuthAndAccountManagementTest {

    @TempDir
    Path tempDir;

    private Path dbPath;
    private DatabaseConnection database;
    private UtilisateurDao utilisateurDao;
    private AdminRecoveryDao adminRecoveryDao;
    private SessionManager sessionManager;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        dbPath = tempDir.resolve("test_pharmacie.db");
        database = new DatabaseConnection(dbPath.toString());
        DatabaseInitializer.initialiser(database);
        utilisateurDao = new UtilisateurDaoJdbc(database);
        adminRecoveryDao = new AdminRecoveryDaoJdbc(database);
        sessionManager = new SessionManager();
        authService = new AuthServiceImpl(utilisateurDao, sessionManager, database, adminRecoveryDao);
    }

    @Test
    void firstLaunchCreatesExactlyOneDefaultAdminWithHashedPassword() {
        assertEquals(1, utilisateurDao.compterAdmins());

        Utilisateur admin = utilisateurDao.trouverAdmin();
        assertNotNull(admin);
        assertEquals("admin", admin.getUsername());
        assertEquals(Role.ADMIN, admin.getRole());
        assertTrue(admin.isDoitChangerMotDePasse());
        assertTrue(admin.isActif());
        assertNotEquals("admin", admin.getMotDePasseHash());
        assertTrue(admin.getMotDePasseHash().startsWith("$2a$"));
        assertTrue(PasswordUtil.verify("admin", admin.getMotDePasseHash()));
    }

    @Test
    void restartingInitializationIsIdempotentAndPreservesChangedAdminCredentials() {
        Utilisateur admin = authService.authentifier("admin", "admin");
        assertTrue(admin.isDoitChangerMotDePasse());
        assertEquals(AdminSetupState.PASSWORD_CHANGE_REQUIRED, authService.getEtatConfigurationAdmin());

        ResultatSetupSecurite setup = authService.initialiserSecuriteAdmin(
            "admin", "SuperSecret123!", "SuperSecret123!");
        assertEquals(AdminSetupState.RECOVERY_CONFIRMATION_REQUIRED, setup.etatConfiguration());
        authService.confirmerCodeRecuperationAdmin();
        assertEquals(AdminSetupState.COMPLETE, authService.getEtatConfigurationAdmin());

        authService.changerUsernameAdmin("boss_admin", "SuperSecret123!");
        authService.deconnecter();

        // Simulate application restarts
        DatabaseInitializer.initialiser(database);
        DatabaseInitializer.initialiser(database);

        assertEquals(1, utilisateurDao.compterAdmins());
        assertNull(utilisateurDao.trouverParUsername("admin"));

        Utilisateur persisted = utilisateurDao.trouverAdmin();
        assertNotNull(persisted);
        assertEquals("boss_admin", persisted.getUsername());
        assertFalse(persisted.isDoitChangerMotDePasse());
        assertTrue(PasswordUtil.verify("SuperSecret123!", persisted.getMotDePasseHash()));
        assertFalse(PasswordUtil.verify("admin", persisted.getMotDePasseHash()));
    }

    @Test
    void defaultAdminMustChangePasswordAndConfirmRecoveryBeforeCreatingUsers() {
        Utilisateur admin = authService.authentifier("admin", "admin");
        assertTrue(admin.isDoitChangerMotDePasse());
        assertEquals(AdminSetupState.PASSWORD_CHANGE_REQUIRED, authService.getEtatConfigurationAdmin());

        // Cannot create users or list users while default password has not been changed
        assertThrows(RegleMetierException.class,
            () -> authService.creerUtilisateur(new NouvelUtilisateur("user1", "Password123!")));
        assertThrows(RegleMetierException.class, () -> authService.listerUtilisateurs());

        // Cannot bypass initial setup via regular password change
        assertThrows(RegleMetierException.class,
            () -> authService.changerMotDePasseAdmin("admin", "NewStrongPass1!", "NewStrongPass1!"));

        // Cannot keep default password
        assertThrows(DonneeInvalideException.class,
            () -> authService.initialiserSecuriteAdmin("admin", "admin", "admin"));

        // Cannot use weak/short password
        assertThrows(DonneeInvalideException.class,
            () -> authService.initialiserSecuriteAdmin("admin", "short1", "short1"));

        // Cannot mismatch confirmation
        assertThrows(DonneeInvalideException.class,
            () -> authService.initialiserSecuriteAdmin("admin", "NewStrongPass1!", "DifferentPass1!"));

        // Valid initial setup advances explicitly to RECOVERY_CONFIRMATION_REQUIRED
        ResultatSetupSecurite setup = authService.initialiserSecuriteAdmin(
            "admin", "NewStrongPass1!", "NewStrongPass1!");
        assertFalse(setup.administrateur().isDoitChangerMotDePasse());
        assertEquals(Role.ADMIN, setup.administrateur().getRole());
        assertEquals(AdminSetupState.RECOVERY_CONFIRMATION_REQUIRED, authService.getEtatConfigurationAdmin());

        // Still cannot create users until recovery code is confirmed
        assertThrows(RegleMetierException.class,
            () -> authService.creerUtilisateur(new NouvelUtilisateur("user1", "UserPass123!")));

        // Confirm recovery code -> COMPLETE
        authService.confirmerCodeRecuperationAdmin();
        assertEquals(AdminSetupState.COMPLETE, authService.getEtatConfigurationAdmin());

        // Now user creation succeeds
        Utilisateur user = authService.creerUtilisateur(new NouvelUtilisateur("user1", "UserPass123!"));
        assertEquals(Role.USER, user.getRole());
    }

    @Test
    void adminCanChangeUsernameAndPasswordAndStillRemainAdmin() {
        loginAdminAndCompleteSetup("AdminPass2026!");

        // Wrong current password rejected
        assertThrows(AuthentificationException.class,
            () -> authService.changerUsernameAdmin("directeur", "wrongpass"));

        Utilisateur renamed = authService.changerUsernameAdmin("Directeur", "AdminPass2026!");
        assertEquals("directeur", renamed.getUsername());
        assertEquals(Role.ADMIN, renamed.getRole());
        assertEquals("directeur", sessionManager.getUtilisateurConnecte().getUsername());

        authService.changerMotDePasseAdmin("AdminPass2026!", "NewAdminPass99!", "NewAdminPass99!");
        assertEquals(AdminSetupState.COMPLETE, authService.getEtatConfigurationAdmin());
        authService.deconnecter();

        assertThrows(AuthentificationException.class,
            () -> authService.authentifier("admin", "AdminPass2026!"));
        assertThrows(AuthentificationException.class,
            () -> authService.authentifier("directeur", "AdminPass2026!"));

        Utilisateur relogged = authService.authentifier("DIRECTEUR", "NewAdminPass99!");
        assertEquals(Role.ADMIN, relogged.getRole());
        assertEquals("directeur", relogged.getUsername());
    }

    @Test
    void adminCanCreateMultipleOrdinaryUsersAndDuplicateUsernamesAreRejected() {
        loginAdminAndCompleteSetup("AdminPass2026!");

        Utilisateur u1 = authService.creerUtilisateur(new NouvelUtilisateur(
            "Pharm_Alice", "Alami", "Alice", "Rabat", "alice@pharma.ma", "AlicePass123!"));
        Utilisateur u2 = authService.creerUtilisateur(new NouvelUtilisateur(
            "bob_prep", "BobPass123!"));

        assertEquals("pharm_alice", u1.getUsername());
        assertEquals(Role.USER, u1.getRole());
        assertFalse(u1.isDoitChangerMotDePasse());
        assertNotEquals("AlicePass123!", u1.getMotDePasseHash());
        assertTrue(u1.getMotDePasseHash().startsWith("$2a$"));

        assertEquals("bob_prep", u2.getUsername());
        assertEquals(Role.USER, u2.getRole());
        assertNull(u2.getEmail());

        // Case-insensitive duplicate username rejected
        assertThrows(RegleMetierException.class,
            () -> authService.creerUtilisateur(new NouvelUtilisateur("PHARM_ALICE", "AnotherPass1!")));
        assertThrows(RegleMetierException.class,
            () -> authService.creerUtilisateur(new NouvelUtilisateur("admin", "AnotherPass1!")));

        // Duplicate email rejected
        assertThrows(RegleMetierException.class,
            () -> authService.creerUtilisateur(new NouvelUtilisateur(
                "charlie", "", "", "", "ALICE@pharma.ma", "CharliePass1!")));

        // Invalid username / password rejected
        assertThrows(DonneeInvalideException.class,
            () -> authService.creerUtilisateur(new NouvelUtilisateur("ab", "ValidPass123!")));
        assertThrows(DonneeInvalideException.class,
            () -> authService.creerUtilisateur(new NouvelUtilisateur("bad user!", "ValidPass123!")));
        assertThrows(DonneeInvalideException.class,
            () -> authService.creerUtilisateur(new NouvelUtilisateur("valid_user", "1234567")));

        assertEquals(1, utilisateurDao.compterAdmins());
        assertEquals(3, authService.listerUtilisateurs().size());
    }

    @Test
    void ordinaryUserCannotCreateAccountsOrPerformAdminOperations() {
        loginAdminAndCompleteSetup("AdminPass2026!");
        Utilisateur user = authService.creerUtilisateur(new NouvelUtilisateur("alice", "AlicePass123!"));
        Utilisateur admin = utilisateurDao.trouverAdmin();
        authService.deconnecter();

        // Unauthenticated caller is blocked
        assertThrows(AutorisationException.class,
            () -> authService.creerUtilisateur(new NouvelUtilisateur("hacker", "HackerPass1!")));
        assertThrows(AutorisationException.class, () -> authService.listerUtilisateurs());
        assertThrows(AutorisationException.class,
            () -> authService.changerUsernameAdmin("pwned", "AdminPass2026!"));
        assertThrows(AutorisationException.class,
            () -> authService.changerMotDePasseAdmin("AdminPass2026!", "PwnedPass1!", "PwnedPass1!"));

        // Log in as ordinary user
        Utilisateur connected = authService.authentifier("alice", "AlicePass123!");
        assertEquals(Role.USER, connected.getRole());

        assertThrows(AutorisationException.class,
            () -> authService.creerUtilisateur(new NouvelUtilisateur("bob", "BobPass123!")));
        assertThrows(AutorisationException.class,
            () -> authService.modifierRole(user.getId(), Role.ADMIN));
        assertThrows(AutorisationException.class,
            () -> authService.modifierRole(admin.getId(), Role.USER));
        assertThrows(AutorisationException.class,
            () -> authService.supprimerUtilisateur(admin.getId()));
        assertThrows(AutorisationException.class,
            () -> authService.changerUsernameAdmin("hacked_admin", "AlicePass123!"));
        assertThrows(AutorisationException.class,
            () -> authService.changerMotDePasseAdmin("AlicePass123!", "HackedPass1!", "HackedPass1!"));
        assertThrows(AutorisationException.class, () -> authService.listerUtilisateurs());
        assertThrows(AutorisationException.class, () -> authService.getEtatConfigurationAdmin());
        assertThrows(AutorisationException.class, () -> authService.confirmerCodeRecuperationAdmin());

        // Even if someone tampers with the in-memory session role, service checks DB and blocks it
        Utilisateur forged = new Utilisateur(
            user.getId(), user.getUsername(), "", "", null, null,
            user.getMotDePasseHash(), Role.ADMIN, false, true);
        sessionManager.ouvrirSession(forged);
        assertThrows(AutorisationException.class,
            () -> authService.creerUtilisateur(new NouvelUtilisateur("evil", "EvilPass123!")));
    }

    @Test
    void databaseAndServicePreventMultipleAdminsPromotionDemotionAndDeletion() throws SQLException {
        loginAdminAndCompleteSetup("AdminPass2026!");
        Utilisateur admin = utilisateurDao.trouverAdmin();
        Utilisateur user = authService.creerUtilisateur(new NouvelUtilisateur("sara", "SaraPass123!"));

        // Service-level guards
        assertThrows(RegleMetierException.class, () -> authService.modifierRole(user.getId(), Role.ADMIN));
        assertThrows(RegleMetierException.class, () -> authService.modifierRole(admin.getId(), Role.USER));
        assertThrows(RegleMetierException.class, () -> authService.supprimerUtilisateur(admin.getId()));

        // DAO-level / SQLite unique index prevents inserting a second ADMIN
        Utilisateur secondAdmin = new Utilisateur(
            0, "admin2", "Two", "Admin", null, null,
            PasswordUtil.hash("SecondAdmin1!"), Role.ADMIN, false, true);
        assertThrows(RegleMetierException.class, () -> utilisateurDao.enregistrer(secondAdmin));

        // DAO-level / SQLite trigger prevents promoting USER -> ADMIN
        Utilisateur promoted = new Utilisateur(
            user.getId(), user.getUsername(), "", "", null, null,
            user.getMotDePasseHash(), Role.ADMIN, false, true);
        assertThrows(RegleMetierException.class, () -> utilisateurDao.mettreAJour(promoted));

        // DAO-level / SQLite trigger prevents demoting ADMIN -> USER
        Utilisateur demoted = new Utilisateur(
            admin.getId(), admin.getUsername(), admin.getNom(), admin.getPrenom(),
            admin.getAdresse(), admin.getEmail(), admin.getMotDePasseHash(), Role.USER, false, true);
        assertThrows(RegleMetierException.class, () -> utilisateurDao.mettreAJour(demoted));

        // DAO-level / SQLite trigger prevents deactivating ADMIN
        Utilisateur deactivated = new Utilisateur(
            admin.getId(), admin.getUsername(), admin.getNom(), admin.getPrenom(),
            admin.getAdresse(), admin.getEmail(), admin.getMotDePasseHash(), Role.ADMIN, false, false);
        assertThrows(RegleMetierException.class, () -> utilisateurDao.mettreAJour(deactivated));

        // DAO-level / SQLite trigger prevents deleting ADMIN
        assertThrows(RegleMetierException.class, () -> utilisateurDao.supprimer(admin.getId()));

        // Raw SQL checks confirm DB-level enforcement independent of Java code
        try (Connection conn = database.getConnection();
             Statement stmt = conn.createStatement()) {
            assertThrows(SQLException.class, () -> stmt.executeUpdate(
                "INSERT INTO utilisateur (username, mot_de_passe_hash, role, actif) "
                    + "VALUES ('rogue', 'hash', 'ADMIN', 1)"));
            assertThrows(SQLException.class, () -> stmt.executeUpdate(
                "UPDATE utilisateur SET role = 'ADMIN' WHERE id = " + user.getId()));
            assertThrows(SQLException.class, () -> stmt.executeUpdate(
                "DELETE FROM utilisateur WHERE id = " + admin.getId()));
        }

        // Still exactly one ADMIN
        assertEquals(1, utilisateurDao.compterAdmins());

        // Ordinary unreferenced user can still be deleted by admin
        authService.supprimerUtilisateur(user.getId());
        assertNull(utilisateurDao.trouverParId(user.getId()));
    }

    @Test
    void authenticationFailureDoesNotLeakAccountExistenceOrStatus() {
        loginAdminAndCompleteSetup("AdminPass2026!");
        authService.creerUtilisateur(new NouvelUtilisateur(
            "inactive_user", "", "", null, null, "ValidPass123!", false));
        authService.deconnecter();

        AuthentificationException unknownUser = assertThrows(AuthentificationException.class,
            () -> authService.authentifier("does_not_exist", "WrongPass1!"));
        AuthentificationException wrongPassword = assertThrows(AuthentificationException.class,
            () -> authService.authentifier("admin", "WrongPass1!"));
        AuthentificationException inactiveUser = assertThrows(AuthentificationException.class,
            () -> authService.authentifier("inactive_user", "ValidPass123!"));

        assertEquals(unknownUser.getMessage(), wrongPassword.getMessage());
        assertEquals(unknownUser.getMessage(), inactiveUser.getMessage());
        assertFalse(sessionManager.estConnecte());
    }

    @Test
    void logoutAndLoginCycleWorksProperly() {
        loginAdminAndCompleteSetup("AdminPass2026!");
        authService.creerUtilisateur(new NouvelUtilisateur("cashier", "CashierPass1!"));
        assertTrue(sessionManager.estAdmin());

        authService.deconnecter();
        assertFalse(sessionManager.estConnecte());
        assertNull(sessionManager.getUtilisateurConnecte());
        assertNull(sessionManager.getRole());

        Utilisateur cashier = authService.authentifier("cashier", "CashierPass1!");
        assertTrue(sessionManager.estConnecte());
        assertFalse(sessionManager.estAdmin());
        assertEquals(Role.USER, sessionManager.getRole());
        assertEquals("cashier", cashier.getUsername());

        authService.deconnecter();
        assertFalse(sessionManager.estConnecte());

        Utilisateur admin = authService.authentifier("admin", "AdminPass2026!");
        assertTrue(sessionManager.estAdmin());
        assertEquals(Role.ADMIN, admin.getRole());
    }

    @Test
    void migrationPreservesExistingRecordsForeignKeysAndDoesNotGrantAdminToLegacyUsers() throws SQLException {
        Path legacyDbPath = tempDir.resolve("legacy.db");
        DatabaseConnection legacyDb = new DatabaseConnection(legacyDbPath.toString());

        String hashNora = PasswordUtil.hash("NoraSecret1!");
        String hashYoussef = PasswordUtil.hash("YoussefSecret1!");

        try (Connection conn = legacyDb.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("""
                CREATE TABLE utilisateur (
                    id                INTEGER PRIMARY KEY AUTOINCREMENT,
                    nom               TEXT    NOT NULL,
                    prenom            TEXT    NOT NULL,
                    adresse           TEXT,
                    email             TEXT    NOT NULL UNIQUE,
                    mot_de_passe_hash TEXT    NOT NULL,
                    role              TEXT    NOT NULL DEFAULT 'PHARMACIEN'
                                      CHECK (role IN ('PHARMACIEN', 'PREPARATEUR')),
                    actif             INTEGER NOT NULL DEFAULT 1 CHECK (actif IN (0, 1))
                )
                """);
            stmt.execute("""
                CREATE TABLE vente (
                    id             INTEGER PRIMARY KEY AUTOINCREMENT,
                    utilisateur_id INTEGER NOT NULL REFERENCES utilisateur(id),
                    annule_par_id  INTEGER REFERENCES utilisateur(id)
                )
                """);

            try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO utilisateur (id, nom, prenom, adresse, email, mot_de_passe_hash, role, actif) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setInt(1, 1);
                ps.setString(2, "Amrani");
                ps.setString(3, "Nora");
                ps.setString(4, "Marrakech");
                ps.setString(5, "nora@pharma.example");
                ps.setString(6, hashNora);
                ps.setString(7, "PHARMACIEN");
                ps.setInt(8, 1);
                ps.executeUpdate();

                ps.setInt(1, 2);
                ps.setString(2, "Bennani");
                ps.setString(3, "Youssef");
                ps.setString(4, "Casa");
                ps.setString(5, "youssef@pharma.example");
                ps.setString(6, hashYoussef);
                ps.setString(7, "PREPARATEUR");
                ps.setInt(8, 0);
                ps.executeUpdate();
            }

            stmt.execute("INSERT INTO vente (utilisateur_id, annule_par_id) VALUES (1, 2)");
        }

        // Run migration twice (idempotency)
        DatabaseInitializer.initialiser(legacyDb);
        DatabaseInitializer.initialiser(legacyDb);

        UtilisateurDao migratedDao = new UtilisateurDaoJdbc(legacyDb);
        assertEquals(1, migratedDao.compterAdmins());

        Utilisateur nora = migratedDao.trouverParId(1);
        assertNotNull(nora);
        assertEquals("nora@pharma.example", nora.getUsername());
        assertEquals("nora@pharma.example", nora.getEmail());
        assertEquals("Amrani", nora.getNom());
        assertEquals("Nora", nora.getPrenom());
        assertEquals(Role.USER, nora.getRole()); // NEVER promoted to ADMIN!
        assertTrue(nora.isActif());
        assertFalse(nora.isDoitChangerMotDePasse());
        assertEquals(hashNora, nora.getMotDePasseHash());

        Utilisateur youssef = migratedDao.trouverParId(2);
        assertNotNull(youssef);
        assertEquals("youssef@pharma.example", youssef.getUsername());
        assertEquals(Role.USER, youssef.getRole());
        assertFalse(youssef.isActif());

        // Legacy user can still authenticate using existing email as username and existing password
        SessionManager legacySession = new SessionManager();
        AdminRecoveryDao legacyRecoveryDao = new AdminRecoveryDaoJdbc(legacyDb);
        AuthService legacyAuth = new AuthServiceImpl(migratedDao, legacySession, legacyDb, legacyRecoveryDao);
        Utilisateur loggedNora = legacyAuth.authentifier("nora@pharma.example", "NoraSecret1!");
        assertEquals(Role.USER, loggedNora.getRole());

        // Foreign keys remain intact
        try (Connection conn = legacyDb.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("PRAGMA foreign_key_check")) {
            assertFalse(rs.next(), "Aucune violation de clé étrangère attendue.");
        }

        // Verify no plaintext passwords stored
        List<Utilisateur> all = migratedDao.listerTous();
        assertEquals(3, all.size());
        for (Utilisateur u : all) {
            assertTrue(u.getMotDePasseHash().startsWith("$2a$")
                || u.getMotDePasseHash().startsWith("pbkdf2_sha256$"));
        }
    }

    @Test
    void inconsistentDatabaseWithNonAdminNamedAdminFailsSafely() throws SQLException {
        Path conflictDbPath = tempDir.resolve("conflict.db");
        DatabaseConnection conflictDb = new DatabaseConnection(conflictDbPath.toString());

        try (Connection conn = conflictDb.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("""
                CREATE TABLE utilisateur (
                    id                INTEGER PRIMARY KEY AUTOINCREMENT,
                    nom               TEXT    NOT NULL,
                    prenom            TEXT    NOT NULL,
                    adresse           TEXT,
                    email             TEXT    NOT NULL UNIQUE,
                    mot_de_passe_hash TEXT    NOT NULL,
                    role              TEXT    NOT NULL DEFAULT 'PHARMACIEN'
                                      CHECK (role IN ('PHARMACIEN', 'PREPARATEUR')),
                    actif             INTEGER NOT NULL DEFAULT 1 CHECK (actif IN (0, 1))
                )
                """);
            stmt.execute("INSERT INTO utilisateur (nom, prenom, email, mot_de_passe_hash, role, actif) "
                + "VALUES ('Legacy', 'User', 'admin', '" + PasswordUtil.hash("OldPass123!") + "', 'PHARMACIEN', 1)");
        }

        assertThrows(PharmacieException.class, () -> DatabaseInitializer.initialiser(conflictDb));

        // Verify existing user was NOT silently promoted to ADMIN
        UtilisateurDao dao = new UtilisateurDaoJdbc(conflictDb);
        assertEquals(0, dao.compterAdmins());
    }

    @Test
    void inconsistentDatabaseWithMultipleAdminsFailsSafely() throws SQLException {
        Path multiAdminPath = tempDir.resolve("multi_admin.db");
        DatabaseConnection multiAdminDb = new DatabaseConnection(multiAdminPath.toString());

        try (Connection conn = multiAdminDb.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("""
                CREATE TABLE utilisateur (
                    id                INTEGER PRIMARY KEY AUTOINCREMENT,
                    nom               TEXT    NOT NULL,
                    prenom            TEXT    NOT NULL,
                    adresse           TEXT,
                    email             TEXT    NOT NULL UNIQUE,
                    mot_de_passe_hash TEXT    NOT NULL,
                    role              TEXT    NOT NULL DEFAULT 'USER',
                    actif             INTEGER NOT NULL DEFAULT 1 CHECK (actif IN (0, 1))
                )
                """);
            String hash = PasswordUtil.hash("OldPass123!");
            stmt.execute("INSERT INTO utilisateur (nom, prenom, email, mot_de_passe_hash, role, actif) "
                + "VALUES ('One', 'Admin', 'admin1@pharma.ma', '" + hash + "', 'ADMIN', 1)");
            stmt.execute("INSERT INTO utilisateur (nom, prenom, email, mot_de_passe_hash, role, actif) "
                + "VALUES ('Two', 'Admin', 'admin2@pharma.ma', '" + hash + "', 'ADMIN', 1)");
        }

        assertThrows(PharmacieException.class, () -> DatabaseInitializer.initialiser(multiAdminDb));
    }

    private void loginAdminAndCompleteSetup(String newPassword) {
        authService.authentifier("admin", "admin");
        authService.initialiserSecuriteAdmin("admin", newPassword, newPassword);
        authService.confirmerCodeRecuperationAdmin();
    }
}
