package com.pharmacie.dao.jdbc;

import com.pharmacie.config.DatabaseConnection;
import com.pharmacie.dao.VenteDao;
import com.pharmacie.model.StatutVente;
import com.pharmacie.model.Vente;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class VenteDaoJdbc implements VenteDao {

    private final DatabaseConnection databaseConnection;

    public VenteDaoJdbc(DatabaseConnection databaseConnection) {
        this.databaseConnection = databaseConnection;
    }

    //objectif de la fonction : on veut enregistrer une vente dans la tab;e VENTE de la bdd
    //elle doit prendre un objet Vente contenant ces informations et les enregistrer dans la bdd , et retourne son identifiant !!
    @Override
    public int ajouter(Vente vente) {
        //je prepare la requete SQL en java 
        //on stocke la requete dans une variable 
        String sql="INSERT INTO VENTE " +"(date_vente,montant_total_cents,statut,utilisateur_id,client_id)" + "VALUES (?,?,?,?,?)";

        try(Connection conn = databaseConnection.getConnection(); //on recupere une connexion a la bdd, pour communiquer a la bdd
        PreparedStatement stmt = conn.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)){ //on  demande a java de preparer notre requete sql , on va remplacer les ? par les vrai valeur
        if (conn.getAutoCommit()) {
            throw new UnsupportedOperationException("L'enregistrement d'une vente exige une transaction partagée avec le stock.");
        }
        //pour leur attribuer des valeurs on utilise les methodes set et preparedstatement
        stmt.setString(1, vente.getDateVente().toString()); // date stockée en texte ISO-8601
        stmt.setInt(2, vente.getMontantTotal().movePointRight(2).intValueExact());
        stmt.setString(3, vente.getStatut().name()); // le statut est stocké en texte
        stmt.setInt(4, vente.getUtilisateurId());

        //dans notre app une vente peut etre realisee sans enregistrer de client , donc si il existe on utilise setInt , sinon on utilise setNull pour enregistrer une requete NULL
        if (vente.getClientId() != null) {
            stmt.setInt(5, vente.getClientId());
        } else {
            stmt.setNull(5, java.sql.Types.INTEGER);
        }

        stmt.executeUpdate(); //demander a la bdd d executer notre INSERT , et retourne aussi le nbr de lignes affectees 

        //
        try (ResultSet rs = stmt.getGeneratedKeys()) { //getGeneratedkey permet de recuperer les cles generees par la bdd, donc on stocke dans un tableau de resultats , 
            if (rs.next()) { //verifie qu un resultat existe 
                return rs.getInt(1); //recuperer la premiere colonne de ResultSetok, ici c est l identifiant 
            }
        }

    } catch (SQLException e) { //on peut iontercepter les exceptions SQL , et e est la variable qui contient les informations sur l erreur,
        throw new RuntimeException("Erreur lors de l'enregistrement de la vente", e);
    }

        return -1;
    }

    //objectif de la fct : recuperer une vente depuis la bdd a partir de son identifiant
    @Override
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
                    return lireVente(rs);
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
                BigDecimal.valueOf(rs.getLong("montant_total_cents"), 2),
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
