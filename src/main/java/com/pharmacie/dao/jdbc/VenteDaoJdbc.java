package com.pharmacie.dao.jdbc;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.pharmacie.config.DatabaseConnection;
import com.pharmacie.dao.LigneVenteDao;
import com.pharmacie.dao.VenteDao;
import com.pharmacie.model.LigneVente;
import com.pharmacie.model.StatutVente;
import com.pharmacie.model.Vente;

public class VenteDaoJdbc implements VenteDao {

    private final DatabaseConnection databaseConnection;
    private final LigneVenteDao ligneVenteDao;
    public VenteDaoJdbc(DatabaseConnection databaseConnection,
                    LigneVenteDao ligneVenteDao) {
    this.databaseConnection = databaseConnection;
    this.ligneVenteDao = ligneVenteDao;
    }

    //objectif de la fonction : on veut enregistrer une vente dans la tab;e VENTE de la bdd
    //elle doit prendre un objet Vente contenant ces informations et les enregistrer dans la bdd , et retourne son identifiant !!
    @Override
public int ajouter(Vente vente, Connection conn) {

    String sql = "INSERT INTO VENTE "
        + "(date_vente, montant_total, statut, utilisateur_id, client_id) "
        + "VALUES (?, ?, ?, ?, ?)";

    try (PreparedStatement stmt = conn.prepareStatement(
            sql, PreparedStatement.RETURN_GENERATED_KEYS)) {

        stmt.setString(1, vente.getDateVente().toString());
        stmt.setBigDecimal(2, vente.getMontantTotal());
        stmt.setString(3, vente.getStatut().name());
        stmt.setInt(4, vente.getUtilisateurId());

        if (vente.getClientId() != null) {
            stmt.setInt(5, vente.getClientId());
        } else {
            stmt.setNull(5, java.sql.Types.INTEGER);
        }

        stmt.executeUpdate();

        try (ResultSet rs = stmt.getGeneratedKeys()) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        }

        throw new SQLException(
            "Impossible de récupérer l'identifiant de la vente."
        );

    } catch (SQLException e) {
        throw new RuntimeException(
            "Erreur lors de l'enregistrement de la vente.", e
        );
    }
}
    //objectif de la fct : recuperer une vente depuis la bdd a partir de son identifiant
    @Override
    //changement : apres ajout de trouverparvente 
    public Vente trouverParId(int vente_id) {

        String sql = "SELECT * FROM VENTE WHERE id = ?";

        try (Connection conn = databaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            //transmettre l identifiant recherche
            stmt.setInt(1, vente_id); //remplace le premier ? par la valeur de vente_id

            //executer la requete
            try (ResultSet rs = stmt.executeQuery()) { //executeQuery execute SELECT et retourne ResultSet

                //verifie si la vente existe
                if (rs.next()) {
                    //exemple pour comprendre : prenons une vente de l id 15
                    //recuperer les info generales de la vente 
                    Vente vente = lireVente(rs); //recupere les infos de la vente 15

                    //recuperer les lignes associees a cette vente 
                    List<LigneVente> lignes = ligneVenteDao.trouverParVente(vente_id); //recupere toutes les lignes de cette vente 

                    //ajouter les lignes a l objet vente
                    vente.setLignes(lignes); //ajoute ces lignes a l objet vente 

                    return vente;
                }
            }

        } catch (SQLException e) {
            throw new RuntimeException("Erreur lors de la recherche de la vente", e);
        }

        return null;
    }

    @Override
    public List<Vente> rechercher(Integer vente_id, String client_nom,
                                 LocalDate dateDebut, LocalDate dateFin) {
        String sql = """
                SELECT v.* FROM vente v
                LEFT JOIN client c ON v.client_id = c.id
                WHERE (?1 IS NULL OR v.id = ?1)
                  AND (?2 IS NULL OR c.nom LIKE ?2)
                  AND (?3 IS NULL OR substr(v.date_vente, 1, 10) >= ?3)
                  AND (?4 IS NULL OR substr(v.date_vente, 1, 10) <= ?4)
                ORDER BY v.date_vente DESC, v.id DESC
                """;
        List<Vente> ventes = new ArrayList<>();
        try (Connection conn = databaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setObject(1, vente_id);
            stmt.setString(2, client_nom == null || client_nom.isBlank() ? null : "%" + client_nom + "%");
            stmt.setString(3, dateDebut == null ? null : dateDebut.toString());
            stmt.setString(4, dateFin == null ? null : dateFin.toString());
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    ventes.add(lireVente(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erreur lors de la recherche des ventes", e);
        }
        return ventes;
    }

    // Construire l'objet Vente à partir des données récupérées depuis la BDD.
    static Vente lireVente(ResultSet rs) throws SQLException {
        int clientValeur = rs.getInt("client_id");
        Integer client_id = rs.wasNull() ? null : clientValeur;
        Vente vente = new Vente(
                LocalDateTime.parse(rs.getString("date_vente")),
                rs.getBigDecimal("montant_total"),
                rs.getInt("utilisateur_id"), client_id);
        vente.setId(rs.getInt("id"));
        vente.setStatut(StatutVente.valueOf(rs.getString("statut")));
        int annulePar = rs.getInt("annule_par_id");
        vente.setAnnuleParId(rs.wasNull() ? null : annulePar);
        String dateAnnulation = rs.getString("date_annulation");
        if (dateAnnulation != null) {
            vente.setDateAnnulation(LocalDateTime.parse(dateAnnulation));
        }
        vente.setMotifAnnulation(rs.getString("motif_annulation"));
        return vente;
    }
    @Override
public void annuler(
        int venteId,
        int annuleParId,
        String motif,
        Connection conn) {

    String sql = """
        UPDATE vente
        SET statut = 'ANNULEE',
            annule_par_id = ?,
            date_annulation = ?,
            motif_annulation = ?
        WHERE id = ? AND statut = 'VALIDEE'
        """;

    try (PreparedStatement stmt = conn.prepareStatement(sql)) {

        stmt.setInt(1, annuleParId);
        stmt.setString(2, LocalDateTime.now().toString());
        stmt.setString(3, motif);
        stmt.setInt(4, venteId);

        int resultat = stmt.executeUpdate();

        if (resultat != 1) {
            throw new IllegalStateException(
                "Vente introuvable ou déjà annulée."
            );
        }

    } catch (SQLException e) {
        throw new RuntimeException(
            "Erreur lors de l'annulation de la vente.", e
        );
    }
}
//----------------------------------------------------------------------------------------------------------------------------------
// Pour une méthode DAO qui exécute une requête SQL, on suit généralement ces étapes :
//1. Préparer la requête SQL dans une variable sql.
//2. Ouvrir la connexion à la base de données avec Connection.
//3. Préparer la requête avec PreparedStatement.
//4. Transmettre les paramètres reçus par la méthode avec setInt(), setString(), etc.
//5. Exécuter la requête :
//   - executeQuery() pour SELECT.
//   - executeUpdate() pour INSERT, UPDATE et DELETE.
//6. Traiter le résultat si nécessaire (ResultSet pour un SELECT).
//7. Gérer les erreurs avec catch.
//-----------------------------------------------------------------------------------------------------------------------------------


}
