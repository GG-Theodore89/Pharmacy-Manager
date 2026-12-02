import com.pharmacie.config.DatabaseConnection;
import org.junit.jupiter.api.Test;

import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.assertNotNull;

public class TestConnexionBDD {

    @Test
    void testerConnexion() throws Exception {

        DatabaseConnection db =
                new DatabaseConnection("pharmacie.db");

        try (Connection conn = db.getConnection()) {

            assertNotNull(conn, "La connexion ne doit pas être null.");

            System.out.println("Connexion réussie !");
            System.out.println("Base de données : "
                    + conn.getMetaData().getURL());
        }
    }
}