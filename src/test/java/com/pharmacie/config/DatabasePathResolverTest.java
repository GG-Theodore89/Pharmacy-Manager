package com.pharmacie.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DatabasePathResolverTest {

    @TempDir
    Path tempDir;

    @Test
    void explicitSystemPropertyOverridesDefaultLocation() {
        String resolved = DatabasePathResolver.resoudreCheminBase(
            "jdbc:sqlite:C:/custom/my.db",
            true,
            tempDir.resolve("appdata"),
            tempDir.resolve("legacy.db")
        );
        assertEquals("C:/custom/my.db", resolved);
    }

    @Test
    void resolvesToUserDataDirAndCreatesDirectory() {
        Path appData = tempDir.resolve("LocalAppData/PharmacyManager");
        String resolved = DatabasePathResolver.resoudreCheminBase(null, true, appData, null);

        assertEquals(appData.resolve("pharmacie.db").toAbsolutePath().toString(), resolved);
        assertTrue(Files.isDirectory(appData));
    }

    @Test
    void devModeSafelyCopiesLegacyDatabaseWithoutDeletingOriginal() throws Exception {
        Path legacy = tempDir.resolve("pharmacie.db");
        Files.writeString(legacy, "legacy-content");

        Path appData = tempDir.resolve("UserData/PharmacyManager");
        String resolved = DatabasePathResolver.resoudreCheminBase(null, false, appData, legacy);

        Path target = Path.of(resolved);
        assertTrue(Files.isRegularFile(target));
        assertEquals("legacy-content", Files.readString(target));
        assertTrue(Files.isRegularFile(legacy), "La base locale d'origine ne doit pas être supprimée.");
    }

    @Test
    void packagedModeNeverCopiesLegacyDatabaseFromWorkingDirectory() throws Exception {
        Path legacy = tempDir.resolve("pharmacie.db");
        Files.writeString(legacy, "dev-data");

        Path appData = tempDir.resolve("UserData/PharmacyManager");
        String resolved = DatabasePathResolver.resoudreCheminBase(null, true, appData, legacy);

        assertFalse(Files.exists(Path.of(resolved)));
    }

    @Test
    void freshDatabaseInitializationCreatesAllDomainAndAuthTables() throws Exception {
        Path freshDbPath = tempDir.resolve("fresh/pharmacie.db");
        Files.createDirectories(freshDbPath.getParent());
        DatabaseConnection db = new DatabaseConnection(freshDbPath.toString());

        DatabaseInitializer.initialiser(db);

        Set<String> tables = new HashSet<>();
        try (Connection conn = db.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT name FROM sqlite_master WHERE type='table'")) {
            while (rs.next()) {
                tables.add(rs.getString(1));
            }
        }

        assertTrue(tables.containsAll(Set.of(
            "utilisateur",
            "admin_recovery",
            "client",
            "fournisseur",
            "produit",
            "approvisionnement",
            "lot",
            "vente",
            "ligne_vente",
            "vente_lot",
            "ticket"
        )));
    }
}
