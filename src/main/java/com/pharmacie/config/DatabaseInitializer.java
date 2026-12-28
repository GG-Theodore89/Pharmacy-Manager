package com.pharmacie.config;

import com.pharmacie.exception.PharmacieException;
import com.pharmacie.security.PasswordUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Initialise et migre de façon idempotente la table {@code utilisateur}
 * ainsi que les contraintes garantissant l'existence d'un unique compte ADMIN.
 */
public final class DatabaseInitializer {

    public static final String DEFAULT_ADMIN_USERNAME = "admin";
    public static final String DEFAULT_ADMIN_PASSWORD = "admin";

    private static final String CREATE_UTILISATEUR_SQL = """
        CREATE TABLE utilisateur (
            id                INTEGER PRIMARY KEY AUTOINCREMENT,
            username          TEXT    NOT NULL COLLATE NOCASE UNIQUE,
            nom               TEXT    NOT NULL DEFAULT '',
            prenom            TEXT    NOT NULL DEFAULT '',
            adresse           TEXT,
            email             TEXT    UNIQUE,
            mot_de_passe_hash TEXT    NOT NULL,
            role              TEXT    NOT NULL DEFAULT 'USER' CHECK (role IN ('ADMIN', 'USER')),
            doit_changer_mdp  INTEGER NOT NULL DEFAULT 0 CHECK (doit_changer_mdp IN (0, 1)),
            actif             INTEGER NOT NULL DEFAULT 1 CHECK (actif IN (0, 1))
        )
        """;

    private static final String CREATE_UTILISATEUR_NEW_SQL =
        CREATE_UTILISATEUR_SQL.replace("CREATE TABLE utilisateur (", "CREATE TABLE utilisateur_new (");

    private static final String CREATE_UNIQUE_ADMIN_INDEX_SQL = """
        CREATE UNIQUE INDEX IF NOT EXISTS idx_utilisateur_unique_admin
        ON utilisateur (role)
        WHERE role = 'ADMIN'
        """;

    private static final String CREATE_PROTECT_ADMIN_DELETE_TRIGGER_SQL = """
        CREATE TRIGGER IF NOT EXISTS trg_utilisateur_protect_admin_delete
        BEFORE DELETE ON utilisateur
        WHEN OLD.role = 'ADMIN'
        BEGIN
            SELECT RAISE(ABORT, 'Le compte administrateur ne peut pas être supprimé.');
        END
        """;

    private static final String CREATE_PROTECT_ADMIN_UPDATE_TRIGGER_SQL = """
        CREATE TRIGGER IF NOT EXISTS trg_utilisateur_protect_admin_update
        BEFORE UPDATE ON utilisateur
        WHEN OLD.role = 'ADMIN' AND (NEW.role != 'ADMIN' OR NEW.actif != 1)
        BEGIN
            SELECT RAISE(ABORT, 'Le compte administrateur ne peut pas être rétrogradé ou désactivé.');
        END
        """;

    private static final String CREATE_PROTECT_USER_PROMOTE_TRIGGER_SQL = """
        CREATE TRIGGER IF NOT EXISTS trg_utilisateur_protect_user_promote
        BEFORE UPDATE OF role ON utilisateur
        WHEN OLD.role != 'ADMIN' AND NEW.role = 'ADMIN'
        BEGIN
            SELECT RAISE(ABORT, 'Un utilisateur ne peut pas être promu administrateur.');
        END
        """;

    private static final String CREATE_ADMIN_RECOVERY_TABLE_SQL = """
        CREATE TABLE IF NOT EXISTS admin_recovery (
            id                  INTEGER PRIMARY KEY CHECK (id = 1),
            utilisateur_id      INTEGER NOT NULL UNIQUE REFERENCES utilisateur(id),
            recovery_code_hash  TEXT    NOT NULL,
            confirme            INTEGER NOT NULL DEFAULT 0 CHECK (confirme IN (0, 1)),
            tentatives_echouees INTEGER NOT NULL DEFAULT 0 CHECK (tentatives_echouees >= 0),
            verrouille_jusqua   TEXT,
            mis_a_jour_le       TEXT    NOT NULL
        )
        """;

    private static final String CREATE_ADMIN_RECOVERY_ONLY_ADMIN_INSERT_TRIGGER_SQL = """
        CREATE TRIGGER IF NOT EXISTS trg_admin_recovery_only_admin_insert
        BEFORE INSERT ON admin_recovery
        WHEN NOT EXISTS (
            SELECT 1 FROM utilisateur WHERE id = NEW.utilisateur_id AND role = 'ADMIN'
        )
        BEGIN
            SELECT RAISE(ABORT, 'La récupération est réservée à l''administrateur.');
        END
        """;

    private static final String CREATE_ADMIN_RECOVERY_ONLY_ADMIN_UPDATE_TRIGGER_SQL = """
        CREATE TRIGGER IF NOT EXISTS trg_admin_recovery_only_admin_update
        BEFORE UPDATE OF utilisateur_id ON admin_recovery
        WHEN NOT EXISTS (
            SELECT 1 FROM utilisateur WHERE id = NEW.utilisateur_id AND role = 'ADMIN'
        )
        BEGIN
            SELECT RAISE(ABORT, 'La récupération est réservée à l''administrateur.');
        END
        """;

    private DatabaseInitializer() {
    }

    public static void initialiser(DatabaseConnection databaseConnection) {
        Objects.requireNonNull(databaseConnection, "La connexion base de données est obligatoire.");

        try {
            boolean tableExiste;
            String createSql;
            Set<String> colonnes;

            try (Connection connection = databaseConnection.getConnection()) {
                createSql = lireSqlTableUtilisateur(connection);
                tableExiste = createSql != null;
                colonnes = tableExiste ? lireColonnes(connection, "utilisateur") : Set.of();
            }

            if (!tableExiste) {
                creerTableEtContraintes(databaseConnection);
            } else if (necessiteMigration(createSql, colonnes)) {
                migrerTableUtilisateur(databaseConnection, colonnes);
            } else {
                verifierAbsenceDoublonAdmin(databaseConnection);
                creerContraintes(databaseConnection);
            }

            garantirAdminUnique(databaseConnection);
        } catch (SQLException exception) {
            throw new PharmacieException(
                "Impossible d'initialiser ou de migrer le schéma d'authentification.", exception);
        }
    }

    private static void creerTableEtContraintes(DatabaseConnection databaseConnection) throws SQLException {
        try (Connection connection = databaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try (Statement stmt = connection.createStatement()) {
                stmt.execute(CREATE_UTILISATEUR_SQL);
                executerContraintes(stmt);
                connection.commit();
            } catch (SQLException exception) {
                rollbackSilencieux(connection, exception);
                throw exception;
            }
        }
    }

    private static void creerContraintes(DatabaseConnection databaseConnection) throws SQLException {
        try (Connection connection = databaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try (Statement stmt = connection.createStatement()) {
                executerContraintes(stmt);
                connection.commit();
            } catch (SQLException exception) {
                rollbackSilencieux(connection, exception);
                throw exception;
            }
        }
    }

    private static void executerContraintes(Statement stmt) throws SQLException {
        stmt.execute(CREATE_UNIQUE_ADMIN_INDEX_SQL);
        stmt.execute(CREATE_PROTECT_ADMIN_DELETE_TRIGGER_SQL);
        stmt.execute(CREATE_PROTECT_ADMIN_UPDATE_TRIGGER_SQL);
        stmt.execute(CREATE_PROTECT_USER_PROMOTE_TRIGGER_SQL);
        stmt.execute(CREATE_ADMIN_RECOVERY_TABLE_SQL);
        stmt.execute(CREATE_ADMIN_RECOVERY_ONLY_ADMIN_INSERT_TRIGGER_SQL);
        stmt.execute(CREATE_ADMIN_RECOVERY_ONLY_ADMIN_UPDATE_TRIGGER_SQL);
    }

    private static boolean necessiteMigration(String createSql, Set<String> colonnes) {
        if (!colonnes.contains("username") || !colonnes.contains("doit_changer_mdp") || !colonnes.contains("role")) {
            return true;
        }
        String sqlNormalise = createSql.toUpperCase(Locale.ROOT);
        if (sqlNormalise.contains("PHARMACIEN") || sqlNormalise.contains("PREPARATEUR")) {
            return true;
        }
        if (!sqlNormalise.contains("'ADMIN'") || !sqlNormalise.contains("'USER'")) {
            return true;
        }
        if (!sqlNormalise.contains("COLLATE NOCASE")) {
            return true;
        }
        return false;
    }

    private static void migrerTableUtilisateur(DatabaseConnection databaseConnection,
                                               Set<String> colonnesExistantes) throws SQLException {
        try (Connection connection = databaseConnection.getConnection()) {
            // Vérifie l'état avant toute modification.
            verifierEtatAvantMigration(connection, colonnesExistantes);

            // PRAGMA foreign_keys doit être exécuté hors transaction en SQLite.
            executerPragma(connection, "PRAGMA foreign_keys = OFF");
            try {
                connection.setAutoCommit(false);
                try (Statement stmt = connection.createStatement()) {
                    stmt.execute("DROP TABLE IF EXISTS utilisateur_new");
                    stmt.execute(CREATE_UTILISATEUR_NEW_SQL);

                    String usernameExpr = construireExpressionUsername(colonnesExistantes);
                    String nomExpr = colonnesExistantes.contains("nom") ? "COALESCE(nom, '')" : "''";
                    String prenomExpr = colonnesExistantes.contains("prenom") ? "COALESCE(prenom, '')" : "''";
                    String adresseExpr = colonnesExistantes.contains("adresse") ? "adresse" : "NULL";
                    String emailExpr = colonnesExistantes.contains("email")
                        ? "CASE WHEN TRIM(COALESCE(email, '')) = '' THEN NULL ELSE TRIM(email) END"
                        : "NULL";
                    String roleExpr = colonnesExistantes.contains("role")
                        ? "CASE WHEN UPPER(TRIM(COALESCE(role, ''))) = 'ADMIN' THEN 'ADMIN' ELSE 'USER' END"
                        : "'USER'";
                    String doitChangerExpr = colonnesExistantes.contains("doit_changer_mdp")
                        ? "CASE WHEN doit_changer_mdp != 0 THEN 1 ELSE 0 END"
                        : "0";
                    String actifExpr = colonnesExistantes.contains("actif")
                        ? "CASE WHEN actif != 0 THEN 1 ELSE 0 END"
                        : "1";

                    String copySql = """
                        INSERT INTO utilisateur_new
                            (id, username, nom, prenom, adresse, email, mot_de_passe_hash, role, doit_changer_mdp, actif)
                        SELECT id, %s, %s, %s, %s, %s, mot_de_passe_hash, %s, %s, %s
                        FROM utilisateur
                        """.formatted(
                            usernameExpr, nomExpr, prenomExpr, adresseExpr,
                            emailExpr, roleExpr, doitChangerExpr, actifExpr
                        );
                    stmt.execute(copySql);

                    stmt.execute("DROP TABLE utilisateur");
                    stmt.execute("ALTER TABLE utilisateur_new RENAME TO utilisateur");
                    executerContraintes(stmt);

                    verifierClesEtrangeres(stmt);
                    connection.commit();
                } catch (SQLException | RuntimeException exception) {
                    rollbackSilencieux(connection, exception);
                    throw exception;
                } finally {
                    connection.setAutoCommit(true);
                }
            } finally {
                executerPragma(connection, "PRAGMA foreign_keys = ON");
            }
        }
    }

    private static void verifierEtatAvantMigration(Connection connection,
                                                   Set<String> colonnes) throws SQLException {
        if (!colonnes.contains("mot_de_passe_hash")) {
            throw new PharmacieException(
                "État incohérent de la base : colonne 'mot_de_passe_hash' manquante dans 'utilisateur'.");
        }

        if (colonnes.contains("role")) {
            int nbAdmins = compterAdmins(connection);
            if (nbAdmins > 1) {
                throw new PharmacieException(
                    "État incohérent de la base : plusieurs comptes administrateurs ("
                        + nbAdmins + ") détectés. Aucune modification effectuée.");
            }
        }

        String usernameExpr = construireExpressionUsername(colonnes);
        String doublonsSql = "SELECT " + usernameExpr + " AS identifiant, COUNT(*) AS nb "
            + "FROM utilisateur GROUP BY LOWER(TRIM(" + usernameExpr + ")) HAVING COUNT(*) > 1";
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(doublonsSql)) {
            if (rs.next()) {
                throw new PharmacieException(
                    "État incohérent de la base : noms d'utilisateur en doublon après normalisation ('"
                        + rs.getString("identifiant") + "').");
            }
        }

        String videsSql = "SELECT COUNT(*) FROM utilisateur WHERE TRIM(COALESCE(" + usernameExpr + ", '')) = ''";
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(videsSql)) {
            if (rs.next() && rs.getInt(1) > 0) {
                throw new PharmacieException(
                    "État incohérent de la base : un ou plusieurs comptes existants n'ont pas d'identifiant.");
            }
        }
    }

    private static String construireExpressionUsername(Set<String> colonnes) {
        if (colonnes.contains("username") && colonnes.contains("email")) {
            return "LOWER(TRIM(COALESCE(NULLIF(TRIM(username), ''), email)))";
        }
        if (colonnes.contains("username")) {
            return "LOWER(TRIM(username))";
        }
        if (colonnes.contains("email")) {
            return "LOWER(TRIM(email))";
        }
        throw new PharmacieException(
            "État incohérent de la base : impossible de déterminer les identifiants utilisateurs existants.");
    }

    private static void verifierAbsenceDoublonAdmin(DatabaseConnection databaseConnection) throws SQLException {
        try (Connection connection = databaseConnection.getConnection()) {
            int nbAdmins = compterAdmins(connection);
            if (nbAdmins > 1) {
                throw new PharmacieException(
                    "État incohérent de la base : plusieurs comptes administrateurs ("
                        + nbAdmins + ") détectés. Aucune modification effectuée.");
            }
        }
    }

    private static void garantirAdminUnique(DatabaseConnection databaseConnection) throws SQLException {
        try (Connection connection = databaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                int nbAdmins = compterAdmins(connection);
                if (nbAdmins == 1) {
                    connection.commit();
                    return;
                }
                if (nbAdmins > 1) {
                    throw new PharmacieException(
                        "État incohérent de la base : plusieurs comptes administrateurs ("
                            + nbAdmins + ") détectés.");
                }

                // Vérifie qu'aucun compte ordinaire n'occupe déjà le nom d'utilisateur 'admin'.
                try (PreparedStatement check = connection.prepareStatement(
                    "SELECT role FROM utilisateur WHERE LOWER(TRIM(username)) = LOWER(TRIM(?))")) {
                    check.setString(1, DEFAULT_ADMIN_USERNAME);
                    try (ResultSet rs = check.executeQuery()) {
                        if (rs.next()) {
                            throw new PharmacieException(
                                "État incohérent de la base : aucun administrateur trouvé et le nom "
                                    + "d'utilisateur '" + DEFAULT_ADMIN_USERNAME
                                    + "' est déjà utilisé par un compte non administrateur.");
                        }
                    }
                }

                String hash = PasswordUtil.hash(DEFAULT_ADMIN_PASSWORD);
                String insertSql = """
                    INSERT INTO utilisateur
                        (username, nom, prenom, adresse, email, mot_de_passe_hash, role, doit_changer_mdp, actif)
                    VALUES (?, ?, ?, ?, ?, ?, 'ADMIN', 1, 1)
                    """;
                try (PreparedStatement insert = connection.prepareStatement(insertSql)) {
                    insert.setString(1, DEFAULT_ADMIN_USERNAME);
                    insert.setString(2, "Administrateur");
                    insert.setString(3, "Admin");
                    insert.setNull(4, Types.VARCHAR);
                    insert.setNull(5, Types.VARCHAR);
                    insert.setString(6, hash);
                    insert.executeUpdate();
                }

                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                rollbackSilencieux(connection, exception);
                throw exception;
            }
        }
    }

    private static int compterAdmins(Connection connection) throws SQLException {
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM utilisateur WHERE UPPER(TRIM(role)) = 'ADMIN'")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static String lireSqlTableUtilisateur(Connection connection) throws SQLException {
        String sql = "SELECT sql FROM sqlite_master WHERE type = 'table' AND name = 'utilisateur'";
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getString("sql") : null;
        }
    }

    private static Set<String> lireColonnes(Connection connection, String table) throws SQLException {
        Set<String> colonnes = new HashSet<>();
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                colonnes.add(rs.getString("name").toLowerCase(Locale.ROOT));
            }
        }
        return colonnes;
    }

    private static void verifierClesEtrangeres(Statement stmt) throws SQLException {
        try (ResultSet rs = stmt.executeQuery("PRAGMA foreign_key_check")) {
            if (rs.next()) {
                throw new PharmacieException(
                    "La migration a détecté une violation d'intégrité référentielle sur la table '"
                        + rs.getString("table") + "'.");
            }
        }
    }

    private static void executerPragma(Connection connection, String pragma) throws SQLException {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(pragma);
        }
    }

    private static void rollbackSilencieux(Connection connection, Throwable initiale) {
        try {
            connection.rollback();
        } catch (SQLException rollbackException) {
            initiale.addSuppressed(rollbackException);
        }
    }
}
