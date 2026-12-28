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

    private static final String[] DOMAIN_SCHEMA_STATEMENTS = {
        """
        CREATE TABLE IF NOT EXISTS client (
            id        INTEGER PRIMARY KEY AUTOINCREMENT,
            nom       TEXT    NOT NULL,
            prenom    TEXT    NOT NULL,
            adresse   TEXT,
            telephone TEXT,
            email     TEXT,
            ordonence TEXT,
            actif     INTEGER NOT NULL DEFAULT 1 CHECK (actif IN (0, 1))
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS fournisseur (
            id        INTEGER PRIMARY KEY AUTOINCREMENT,
            nom       TEXT    NOT NULL,
            telephone TEXT,
            email     TEXT,
            adresse   TEXT,
            actif     INTEGER NOT NULL DEFAULT 1 CHECK (actif IN (0, 1))
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS produit (
            id             INTEGER PRIMARY KEY AUTOINCREMENT,
            type           TEXT    NOT NULL CHECK (type IN ('MEDICAMENT', 'PARAPHARMACIE')),
            nom            TEXT    NOT NULL,
            description    TEXT,
            prix_vente     DECIMAL(12,2) NOT NULL CHECK (typeof(prix_vente) IN ('integer', 'real') AND prix_vente >= 0 AND prix_vente = round(prix_vente, 2)),
            seuil_alerte   INTEGER NOT NULL DEFAULT 0 CHECK (seuil_alerte >= 0),
            actif          INTEGER NOT NULL DEFAULT 1 CHECK (actif IN (0, 1)),
            sur_ordonnance INTEGER CHECK (sur_ordonnance IN (0, 1))
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS approvisionnement (
            id                     INTEGER PRIMARY KEY AUTOINCREMENT,
            date_approvisionnement TEXT    NOT NULL,
            date_reception         TEXT    NOT NULL,
            fournisseur_id         INTEGER REFERENCES fournisseur(id),
            utilisateur_id         INTEGER NOT NULL REFERENCES utilisateur(id)
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS lot (
            id                   INTEGER PRIMARY KEY AUTOINCREMENT,
            approvisionnement_id INTEGER NOT NULL REFERENCES approvisionnement(id),
            produit_id           INTEGER NOT NULL REFERENCES produit(id),
            numero_lot           TEXT    NOT NULL,
            date_peremption      TEXT    NOT NULL,
            quantite_initiale    INTEGER NOT NULL CHECK (quantite_initiale > 0),
            quantite_disponible  INTEGER NOT NULL,
            UNIQUE (produit_id, numero_lot),
            CHECK (quantite_disponible >= 0 AND quantite_disponible <= quantite_initiale)
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS vente (
            id               INTEGER PRIMARY KEY AUTOINCREMENT,
            date_vente       TEXT    NOT NULL,
            montant_total    DECIMAL(12,2) NOT NULL CHECK (typeof(montant_total) IN ('integer', 'real') AND montant_total >= 0 AND montant_total = round(montant_total, 2)),
            statut           TEXT    NOT NULL CHECK (statut IN ('VALIDEE', 'ANNULEE')),
            utilisateur_id   INTEGER NOT NULL REFERENCES utilisateur(id),
            client_id        INTEGER REFERENCES client(id),
            annule_par_id    INTEGER REFERENCES utilisateur(id),
            date_annulation  TEXT,
            motif_annulation TEXT,
            CHECK (statut = 'VALIDEE' OR (date_annulation IS NOT NULL AND annule_par_id IS NOT NULL))
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS ligne_vente (
            id            INTEGER PRIMARY KEY AUTOINCREMENT,
            vente_id      INTEGER NOT NULL REFERENCES vente(id),
            produit_id    INTEGER NOT NULL REFERENCES produit(id),
            quantite      INTEGER NOT NULL CHECK (quantite > 0),
            prix_unitaire DECIMAL(12,2) NOT NULL CHECK (typeof(prix_unitaire) IN ('integer', 'real') AND prix_unitaire >= 0 AND prix_unitaire = round(prix_unitaire, 2))
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS vente_lot (
            id                INTEGER PRIMARY KEY AUTOINCREMENT,
            ligne_vente_id    INTEGER NOT NULL REFERENCES ligne_vente(id),
            lot_id            INTEGER NOT NULL REFERENCES lot(id),
            quantite_prelevee INTEGER NOT NULL CHECK (quantite_prelevee > 0)
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS ticket (
            id       INTEGER PRIMARY KEY AUTOINCREMENT,
            numero   TEXT    NOT NULL UNIQUE,
            vente_id INTEGER NOT NULL UNIQUE REFERENCES vente(id)
        )
        """
    };

    private record IndexSpec(String table, String[] colonnes, String createSql) {
    }

    private static final IndexSpec[] DOMAIN_INDEXES = {
        new IndexSpec("ligne_vente", new String[]{"vente_id"},
            "CREATE INDEX IF NOT EXISTS idx_ligne_vente_vente ON ligne_vente (vente_id)"),
        new IndexSpec("lot", new String[]{"approvisionnement_id"},
            "CREATE INDEX IF NOT EXISTS idx_lot_approvisionnement ON lot (approvisionnement_id)"),
        new IndexSpec("lot", new String[]{"produit_id", "date_peremption"},
            "CREATE INDEX IF NOT EXISTS idx_lot_produit_peremption ON lot (produit_id, date_peremption)"),
        new IndexSpec("vente", new String[]{"date_vente"},
            "CREATE INDEX IF NOT EXISTS idx_vente_date ON vente (date_vente)"),
        new IndexSpec("vente_lot", new String[]{"ligne_vente_id"},
            "CREATE INDEX IF NOT EXISTS idx_vente_lot_ligne ON vente_lot (ligne_vente_id)"),
        new IndexSpec("vente_lot", new String[]{"lot_id"},
            "CREATE INDEX IF NOT EXISTS idx_vente_lot_lot ON vente_lot (lot_id)")
    };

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
            creerTablesDomaineSiAbsentes(databaseConnection);
        } catch (SQLException exception) {
            throw new PharmacieException(
                "Impossible d'initialiser ou de migrer le schéma d'authentification.", exception);
        }
    }

    private static void creerTablesDomaineSiAbsentes(DatabaseConnection databaseConnection)
        throws SQLException {
        try (Connection connection = databaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try (Statement stmt = connection.createStatement()) {
                for (String sql : DOMAIN_SCHEMA_STATEMENTS) {
                    stmt.execute(sql);
                }
                for (IndexSpec index : DOMAIN_INDEXES) {
                    Set<String> colonnes = lireColonnes(connection, index.table());
                    boolean toutesPresentes = true;
                    for (String col : index.colonnes()) {
                        if (!colonnes.contains(col)) {
                            toutesPresentes = false;
                            break;
                        }
                    }
                    if (toutesPresentes) {
                        stmt.execute(index.createSql());
                    }
                }
                connection.commit();
            } catch (SQLException exception) {
                rollbackSilencieux(connection, exception);
                throw exception;
            }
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
