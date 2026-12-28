package com.pharmacie.config;

import com.pharmacie.exception.PharmacieException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Résout l'emplacement persistant de la base SQLite afin d'éviter de la
 * stocker dans le répertoire d'installation Windows ou dans un dossier temporaire.
 */
public final class DatabasePathResolver {

    public static final String DB_URL_PROPERTY = "pharmacie.db.url";
    public static final String MODE_PROPERTY = "pharmacie.mode";
    public static final String PACKAGED_MODE = "packaged";
    public static final String APP_DIR_NAME = "PharmacyManager";
    public static final String DB_FILE_NAME = "pharmacie.db";
    private static final String SQLITE_PREFIX = "jdbc:sqlite:";

    private DatabasePathResolver() {
    }

    public static String resoudreCheminBase() {
        return resoudreCheminBase(
            System.getProperty(DB_URL_PROPERTY),
            PACKAGED_MODE.equalsIgnoreCase(System.getProperty(MODE_PROPERTY)),
            dossierDonneesUtilisateur(),
            Path.of(DB_FILE_NAME)
        );
    }

    static String resoudreCheminBase(String propertyUrl,
                                     boolean packaged,
                                     Path userDataDir,
                                     Path legacyLocalPath) {
        if (propertyUrl != null && !propertyUrl.isBlank()) {
            return propertyUrl.trim().replaceFirst("^" + SQLITE_PREFIX, "");
        }

        Path cible = userDataDir.resolve(DB_FILE_NAME);
        try {
            Files.createDirectories(userDataDir);

            // Migration sûre et non destructive depuis un éventuel pharmacie.db de développement.
            // En mode packagé, on ne lit jamais de base locale dans le répertoire d'installation.
            if (!packaged
                && Files.notExists(cible)
                && legacyLocalPath != null
                && Files.isRegularFile(legacyLocalPath)) {
                Path fichierTemp = userDataDir.resolve(DB_FILE_NAME + ".migrating");
                Files.copy(legacyLocalPath, fichierTemp, StandardCopyOption.REPLACE_EXISTING);
                Files.move(fichierTemp, cible, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            throw new PharmacieException(
                "Impossible de préparer le répertoire de données persistant : " + userDataDir,
                exception
            );
        }

        return cible.toAbsolutePath().toString();
    }

    public static Path dossierDonneesUtilisateur() {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            String localAppData = System.getenv("LOCALAPPDATA");
            if (localAppData != null && !localAppData.isBlank()) {
                return Path.of(localAppData, APP_DIR_NAME);
            }
        } else if (os.contains("mac")) {
            String userHome = System.getProperty("user.home", "");
            if (!userHome.isBlank()) {
                return Path.of(userHome, "Library", "Application Support", APP_DIR_NAME);
            }
        } else {
            String xdgDataHome = System.getenv("XDG_DATA_HOME");
            if (xdgDataHome != null && !xdgDataHome.isBlank()) {
                return Path.of(xdgDataHome, APP_DIR_NAME);
            }
            String userHome = System.getProperty("user.home", "");
            if (!userHome.isBlank()) {
                return Path.of(userHome, ".local", "share", APP_DIR_NAME);
            }
        }
        return Path.of(System.getProperty("user.home", "."), APP_DIR_NAME);
    }
}
