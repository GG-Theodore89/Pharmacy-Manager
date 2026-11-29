package com.pharmacie.dao.impl;

import com.pharmacie.dao.VenteDAO;
import com.pharmacie.model.Vente;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.time.LocalDate;

<<<<<<< Updated upstream
public class VenteDAOImpl implements VenteDAO {
=======
import java.util.List;
import com.pharmacie.model.LigneVente;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class VenteDaoJdbc implements VenteDao {

    private final DatabaseConnection databaseConnection;
    private final LigneVenteDao ligneVenteDao;
    public VenteDaoJdbc(DatabaseConnection databaseConnection,
                    LigneVenteDao ligneVenteDao) {
    this.databaseConnection = databaseConnection;
    this.ligneVenteDao = ligneVenteDao;
    }
>>>>>>> Stashed changes

    //objectif de la fonction : on veut enregistrer une vente dans la tab;e VENTE de la bdd
    //elle doit prendre un objet Vente contenant ces informations et les enregistrer dans la bdd , et retourne son identifiant !!
    @Override
public int ajouter(Vente vente, Connection conn) {

<<<<<<< Updated upstream
        try(Connection conn = DBConnection.getConnection(); //on recupere une connexion a la bdd, pour communiquer a la bdd
        PreparedStatement stmt = conn.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)){ //on  demande a java de preparer notre requete sql , on va remplacer les ? par les vrai valeur
        //pour leur attribuer des valeurs on utilise les methodes set et preparedstatement
        stmt.setTimestamp(1, java.sql.Timestamp.valueOf(vente.getDateVente())); //stmt : notre requete preparee , setInt : on affecte une valeur entiere , 2: le deuxieme ? de la requete , vente.getMontangttotalcents() : on recupere le montant depuis notre objet vente 
        stmt.setInt(2, vente.getMontantTotalCents());
        stmt.setInt(3, vente.getStatut().ordinal()); // ordinal transforme la position de l element dans l enum en entier 
        stmt.setInt(4, vente.getUtilisateur_id());

        //dans notre app une vente peut etre realisee sans enregistrer de client , donc si il existe on utilise setInt , sinon on utilise setNull pour enregistrer une requete NULL
        if (vente.getClient_id() != null) {
            stmt.setInt(5, vente.getClient_id());
=======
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
>>>>>>> Stashed changes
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

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            //transmettre l identifiant recherche
            stmt.setInt(1, vente_id); //remplace le premier ? par la valeur de vente_id

            //executer la requete
            try (ResultSet rs = stmt.executeQuery()) { //executeQuery execute SELECT et retourne ResultSet

                //verifie si la vente existe
                if (rs.next()) {
<<<<<<< Updated upstream

                    //recuperer les donnees depuis la BDD
                    int id = rs.getInt("id");
                    LocalDateTime date_vente = rs.getTimestamp("date_vente").toLocalDateTime();
                    int montant_total_cents = rs.getInt("montant_total_cents");
                    StatutVente statut = StatutVente.values()[rs.getInt("statut")];
                    int utilisateur_id = rs.getInt("utilisateur_id");
                    int clientValeur = rs.getInt("client_id");
                    Integer client_id = rs.wasNull() ? null : clientValeur;

                    //construire et retourner l objet Vente
                    Vente vente = new Vente(id, date_vente, montant_total_cents, statut, utilisateur_id, client_id);
=======
                    //exemple pour comprendre : prenons une vente de l id 15
                    //recuperer les info generales de la vente 
                    Vente vente = lireVente(rs); //recupere les infos de la vente 15

                    //recuperer les lignes associees a cette vente 
                    List<LigneVente lignes = ligneVenteDao.trouverParVente(vente_id); //recupere toutes les lignes de cette vente 

                    //ajouter les lignes a l objet vente
                    vente.setLignes(lignes); //ajoute ces lignes a l objet vente 

>>>>>>> Stashed changes
                    return vente;
                }
            }

        } catch (SQLException e) {
            throw new RuntimeException("Erreur lors de la recherche de la vente", e);
        }

        return null;
    }

<<<<<<< Updated upstream
=======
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
                rs.getBigDecimal("montant_total")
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

>>>>>>> Stashed changes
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