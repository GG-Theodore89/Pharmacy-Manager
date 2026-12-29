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
import com.pharmacie.exception.RegleMetierException;
import com.pharmacie.model.AdminRecovery;
import com.pharmacie.model.AdminSetupState;
import com.pharmacie.model.Role;
import com.pharmacie.model.Utilisateur;
import com.pharmacie.security.PasswordUtil;
import com.pharmacie.security.RecoveryCodeUtil;
import com.pharmacie.security.SessionManager;
import com.pharmacie.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class AdminRecoveryTest {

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
        dbPath = tempDir.resolve("recovery_test.db");
        database = new DatabaseConnection(dbPath.toString());
        DatabaseInitializer.initialiser(database);
        utilisateurDao = new UtilisateurDaoJdbc(database);
        adminRecoveryDao = new AdminRecoveryDaoJdbc(database);
        sessionManager = new SessionManager();
        authService = new AuthServiceImpl(utilisateurDao, sessionManager, database, adminRecoveryDao);
    }

    @Test
    void recoveryCodeGeneratedOnFirstPasswordChangeUsesSha256AndNeverPlaintext() {
        authService.authentifier("admin", "admin");
        assertEquals(AdminSetupState.PASSWORD_CHANGE_REQUIRED, authService.getEtatConfigurationAdmin());
        assertNull(adminRecoveryDao.trouver());

        ResultatSetupSecurite setup = authService.initialiserSecuriteAdmin(
            "admin", "StrongAdminPass1!", "StrongAdminPass1!");

        String code = setup.codeRecuperationEnClair();
        assertNotNull(code);
        assertEquals(39, code.length()); // 32 Base32 chars (160 bits) + 7 hyphens
        assertEquals(AdminSetupState.RECOVERY_CONFIRMATION_REQUIRED, setup.etatConfiguration());
        assertEquals(AdminSetupState.RECOVERY_CONFIRMATION_REQUIRED, authService.getEtatConfigurationAdmin());

        // Stored hash uses SHA-256 (not BCrypt, not plaintext)
        AdminRecovery stored = adminRecoveryDao.trouver();
        assertNotNull(stored);
        assertFalse(stored.isConfirme());
        assertTrue(stored.getRecoveryCodeHash().startsWith("sha256$"));
        assertEquals(71, stored.getRecoveryCodeHash().length()); // "sha256$" + 64 hex chars
        assertFalse(stored.getRecoveryCodeHash().contains(code));
        assertFalse(stored.getRecoveryCodeHash().contains(RecoveryCodeUtil.normaliser(code)));
        assertTrue(RecoveryCodeUtil.verifier(code, stored.getRecoveryCodeHash()));
        // Password remains BCrypt hashed
        assertTrue(utilisateurDao.trouverAdmin().getMotDePasseHash().startsWith("$2a$"));

        // Different calls produce distinct codes
        String another = RecoveryCodeUtil.generer();
        assertNotEquals(code, another);
    }

    @Test
    void adminCannotFinishSetupOrUseUnconfirmedCodeBeforeConfirmation() {
        authService.authentifier("admin", "admin");
        ResultatSetupSecurite setup = authService.initialiserSecuriteAdmin(
            "admin", "StrongAdminPass1!", "StrongAdminPass1!");
        String code = setup.codeRecuperationEnClair();

        // Setup not complete yet: admin actions blocked
        assertEquals(AdminSetupState.RECOVERY_CONFIRMATION_REQUIRED, authService.getEtatConfigurationAdmin());
        assertThrows(RegleMetierException.class,
            () -> authService.creerUtilisateur(new NouvelUtilisateur("alice", "AlicePass123!")));
        assertThrows(RegleMetierException.class, () -> authService.listerUtilisateurs());
        assertThrows(RegleMetierException.class,
            () -> authService.changerUsernameAdmin("newadmin", "StrongAdminPass1!"));

        // Unconfirmed recovery code cannot be used for recovery yet
        authService.deconnecter();
        assertThrows(AuthentificationException.class,
            () -> authService.verifierCodeRecuperationAdmin(code));

        // Simulate app restart while in RECOVERY_CONFIRMATION_REQUIRED
        DatabaseInitializer.initialiser(database);
        authService.authentifier("admin", "StrongAdminPass1!");
        assertEquals(AdminSetupState.RECOVERY_CONFIRMATION_REQUIRED, authService.getEtatConfigurationAdmin());

        // Regenerate pending code, confirm it, then setup completes
        ResultatSetupSecurite regenerated = authService.regenererCodeRecuperationEnAttente();
        assertNotEquals(code, regenerated.codeRecuperationEnClair());
        authService.confirmerCodeRecuperationAdmin();
        assertEquals(AdminSetupState.COMPLETE, authService.getEtatConfigurationAdmin());

        // Now admin actions work
        Utilisateur alice = authService.creerUtilisateur(new NouvelUtilisateur("alice", "AlicePass123!"));
        assertEquals(Role.USER, alice.getRole());

        // Old unconfirmed code does NOT work; new confirmed code works
        authService.deconnecter();
        assertThrows(AuthentificationException.class,
            () -> authService.verifierCodeRecuperationAdmin(code));
        assertDoesNotThrow(
            () -> authService.verifierCodeRecuperationAdmin(regenerated.codeRecuperationEnClair()));
    }

    @Test
    void validRecoveryCodeResetsPasswordRotatesCodeAndInvalidatesOldCode() {
        String initialCode = setupAdminAndConfirm("InitialPass1!");
        authService.deconnecter();

        // Accept normalized input (lowercase, no hyphens, spaces)
        String messedFormatting = "  " + initialCode.replace("-", "").toLowerCase() + "  ";
        assertDoesNotThrow(() -> authService.verifierCodeRecuperationAdmin(messedFormatting));

        // Reset password atomically
        ResultatSetupSecurite reset = authService.reinitialiserMotDePasseAdminAvecCode(
            messedFormatting, "RecoveredPass2!", "RecoveredPass2!");

        String rotatedCode = reset.codeRecuperationEnClair();
        assertNotNull(rotatedCode);
        assertNotEquals(initialCode, rotatedCode);
        assertEquals(AdminSetupState.RECOVERY_CONFIRMATION_REQUIRED, reset.etatConfiguration());
        assertEquals(AdminSetupState.RECOVERY_CONFIRMATION_REQUIRED, authService.getEtatConfigurationAdmin());

        // Single-admin invariant preserved
        assertEquals(1, utilisateurDao.compterAdmins());
        assertEquals(Role.ADMIN, reset.administrateur().getRole());

        // Confirm the new code
        authService.confirmerCodeRecuperationAdmin();
        assertEquals(AdminSetupState.COMPLETE, authService.getEtatConfigurationAdmin());
        authService.deconnecter();

        // Old password and old recovery code no longer work
        assertThrows(AuthentificationException.class,
            () -> authService.authentifier("admin", "InitialPass1!"));
        assertThrows(AuthentificationException.class,
            () -> authService.verifierCodeRecuperationAdmin(initialCode));
        assertThrows(AuthentificationException.class,
            () -> authService.reinitialiserMotDePasseAdminAvecCode(
                initialCode, "ThirdPass3!", "ThirdPass3!"));

        // New password works
        Utilisateur relogged = authService.authentifier("admin", "RecoveredPass2!");
        assertEquals(Role.ADMIN, relogged.getRole());
        authService.deconnecter();

        // New recovery code works
        assertDoesNotThrow(() -> authService.verifierCodeRecuperationAdmin(rotatedCode));
    }

    @Test
    void failedRecoveryLeavesPreviousPasswordAndOldRecoveryCodeIntact() {
        String initialCode = setupAdminAndConfirm("InitialPass1!");
        authService.deconnecter();

        // Short password fails -> old password & old code remain intact
        assertThrows(DonneeInvalideException.class,
            () -> authService.reinitialiserMotDePasseAdminAvecCode(initialCode, "short", "short"));

        // Mismatched confirmation fails -> old password & old code remain intact
        assertThrows(DonneeInvalideException.class,
            () -> authService.reinitialiserMotDePasseAdminAvecCode(
                initialCode, "ValidNewPass2!", "MismatchPass2!"));

        // Reusing current password fails -> old password & old code remain intact
        assertThrows(DonneeInvalideException.class,
            () -> authService.reinitialiserMotDePasseAdminAvecCode(
                initialCode, "InitialPass1!", "InitialPass1!"));

        // Old password still works
        assertNotNull(authService.authentifier("admin", "InitialPass1!"));
        authService.deconnecter();

        // Old recovery code is still valid and still works for a successful recovery
        ResultatSetupSecurite reset = authService.reinitialiserMotDePasseAdminAvecCode(
            initialCode, "ActuallyNewPass2!", "ActuallyNewPass2!");
        assertEquals(Role.ADMIN, reset.administrateur().getRole());
        assertNotEquals(initialCode, reset.codeRecuperationEnClair());
    }

    @Test
    void incorrectRecoveryCodeIncrementsAttemptsLocksAndPersistsAcrossRestart() {
        String validCode = setupAdminAndConfirm("InitialPass1!");
        authService.deconnecter();

        String wrongCode = RecoveryCodeUtil.generer();
        for (int i = 0; i < AuthService.MAX_TENTATIVES_RECUPERATION; i++) {
            AuthentificationException ex = assertThrows(AuthentificationException.class,
                () -> authService.verifierCodeRecuperationAdmin(wrongCode));
            assertEquals("Code de récupération invalide.", ex.getMessage());
        }

        // Now locked out: even the valid code is rejected
        AuthentificationException lockedEx = assertThrows(AuthentificationException.class,
            () -> authService.verifierCodeRecuperationAdmin(validCode));
        assertTrue(lockedEx.getMessage().toLowerCase().contains("tentatives"));

        assertThrows(AuthentificationException.class,
            () -> authService.reinitialiserMotDePasseAdminAvecCode(
                validCode, "NewAfterLock1!", "NewAfterLock1!"));

        // Restarting app does NOT clear the lockout or recovery hash
        DatabaseInitializer.initialiser(database);
        SessionManager restartedSession = new SessionManager();
        AuthService restartedAuth = new AuthServiceImpl(
            new UtilisateurDaoJdbc(database),
            restartedSession,
            database,
            new AdminRecoveryDaoJdbc(database)
        );
        AdminRecovery afterRestart = adminRecoveryDao.trouver();
        assertNotNull(afterRestart);
        assertEquals(AuthService.MAX_TENTATIVES_RECUPERATION, afterRestart.getTentativesEchouees());
        assertTrue(afterRestart.estVerrouille(Instant.now()));

        assertThrows(AuthentificationException.class,
            () -> restartedAuth.verifierCodeRecuperationAdmin(validCode));
    }

    @Test
    void concurrentFailedRecoveryAttemptsCannotBypassAttemptLimit() throws Exception {
        String validCode = setupAdminAndConfirm("InitialPass1!");
        authService.deconnecter();

        int threadCount = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            String wrong = RecoveryCodeUtil.generer();
            futures.add(executor.submit(() -> {
                SessionManager localSession = new SessionManager();
                AuthService localAuth = new AuthServiceImpl(
                    new UtilisateurDaoJdbc(database),
                    localSession,
                    database,
                    new AdminRecoveryDaoJdbc(database)
                );
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                assertThrows(AuthentificationException.class,
                    () -> localAuth.verifierCodeRecuperationAdmin(wrong));
                return null;
            }));
        }

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();
        for (Future<?> future : futures) {
            future.get(15, TimeUnit.SECONDS);
        }
        executor.shutdown();

        AdminRecovery afterBurst = adminRecoveryDao.trouver();
        assertNotNull(afterBurst);
        // Once locked at 5 failures, subsequent concurrent attempts cannot increment past 5
        assertEquals(AuthService.MAX_TENTATIVES_RECUPERATION, afterBurst.getTentativesEchouees());
        assertTrue(afterBurst.estVerrouille(Instant.now()));

        // Valid code is blocked by the persisted lockout
        assertThrows(AuthentificationException.class,
            () -> authService.verifierCodeRecuperationAdmin(validCode));
    }

    @Test
    void ordinaryUsersCannotAccessAdminRecoveryAtServiceOrDatabaseLevel() throws SQLException {
        String adminCode = setupAdminAndConfirm("InitialPass1!");
        Utilisateur user = authService.creerUtilisateur(new NouvelUtilisateur("bob", "BobPass123!"));
        authService.deconnecter();

        // Ordinary user logs in
        authService.authentifier("bob", "BobPass123!");
        assertThrows(AutorisationException.class, () -> authService.getEtatConfigurationAdmin());
        assertThrows(AutorisationException.class,
            () -> authService.initialiserSecuriteAdmin("BobPass123!", "OtherPass1!", "OtherPass1!"));
        assertThrows(AutorisationException.class, () -> authService.regenererCodeRecuperationEnAttente());
        assertThrows(AutorisationException.class, () -> authService.confirmerCodeRecuperationAdmin());

        // DB trigger blocks assigning admin_recovery to an ordinary user
        try (Connection conn = database.getConnection();
             Statement stmt = conn.createStatement()) {
            assertThrows(SQLException.class, () -> stmt.executeUpdate(
                "UPDATE admin_recovery SET utilisateur_id = " + user.getId() + " WHERE id = 1"));
            assertThrows(SQLException.class, () -> stmt.executeUpdate(
                "INSERT INTO admin_recovery (id, utilisateur_id, recovery_code_hash, confirme, tentatives_echouees, mis_a_jour_le) "
                    + "VALUES (2, " + user.getId() + ", 'sha256$abc', 1, 0, '" + Instant.now() + "')"));
        }

        // Bob's password is not affected by admin recovery
        authService.deconnecter();
        authService.reinitialiserMotDePasseAdminAvecCode(adminCode, "AdminReset2!", "AdminReset2!");
        authService.confirmerCodeRecuperationAdmin();
        authService.deconnecter();

        Utilisateur bob = authService.authentifier("bob", "BobPass123!");
        assertEquals(Role.USER, bob.getRole());
        assertFalse(PasswordUtil.verify("AdminReset2!", bob.getMotDePasseHash()));
    }

    private String setupAdminAndConfirm(String password) {
        authService.authentifier("admin", "admin");
        ResultatSetupSecurite setup = authService.initialiserSecuriteAdmin("admin", password, password);
        authService.confirmerCodeRecuperationAdmin();
        return setup.codeRecuperationEnClair();
    }
}
