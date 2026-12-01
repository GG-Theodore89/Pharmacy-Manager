package com.pharmacie.dao.jdbc;
//implementation du contrat LotDao avec JDBC et SQLite.

//La Connection est celle de la transaction en cours : ce DAO ne la ferme JAMAIS et ne fait JAMAIS commit/rollback
//(c'est le service qui pilote la transaction : begin / commit / rollback).

import com.pharmacie.dao.LotDao;
import com.pharmacie.dao.LotValidation;
import com.pharmacie.model.Lot;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// Rôle : traduire chaque méthode de LotDao en requête SQL sur la table lot, et chaque ligne
public class LotDaoJdbc implements LotDao {

    private static final String COLONNES = "id, approvisionnement_id, produit_id, numero_lot, date_peremption, quantite_initiale, quantite_disponible"; // final
                                                                                                                                                        // et
                                                                                                                                                        // static
                                                                                                                                                        // donne
                                                                                                                                                        // un
                                                                                                                                                        // attribut
                                                                                                                                                        // partage
                                                                                                                                                        // mais
                                                                                                                                                        // qui
                                                                                                                                                        // acceptent
                                                                                                                                                        // qu
                                                                                                                                                        // une
                                                                                                                                                        // seule
                                                                                                                                                        // valeur

    private final Connection connection;

    public LotDaoJdbc(Connection connection) {
        this.connection = connection;
    }

    @Override
    public void enregistrer(Lot lot) {
        LotValidation.verifierNouveauLot(lot); // meme refus que LotDaoMemoire
        String sql = "INSERT INTO lot (approvisionnement_id, produit_id, numero_lot, date_peremption, "
                + "quantite_initiale, quantite_disponible) VALUES (?, ?, ?, ?, ?, ?)";
        try {
            if (numeroDejaUtilise(lot)) { // RG-23 (la contrainte UNIQUE reste le filet de securite)
                throw new IllegalArgumentException("Le numéro de lot « " + lot.getNumeroLot()
                        + " » est déjà utilisé pour ce produit.");
            }
            try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, lot.getApprovisionnementId());
                ps.setInt(2, lot.getProduitId());
                ps.setString(3, lot.getNumeroLot());
                ps.setString(4, lot.getDatePeremption().toString()); // LocalDate -> texte ISO (2027-03-31)
                ps.setInt(5, lot.getQuantiteInitiale());
                ps.setInt(6, lot.getQuantiteDisponible());
                ps.executeUpdate();
                try (ResultSet cles = ps.getGeneratedKeys()) {
                    if (cles.next()) {
                        lot.setId(cles.getInt(1)); // on renseigne l'id genere sur l'objet
                    }
                }
            }
        } catch (SQLException e) {
            throw convertir(e, "enregistrement d'un lot");
        }
    }

    @Override
    public Optional<Lot> trouverParId(int id) {
        List<Lot> trouves = requete("SELECT " + COLONNES + " FROM lot WHERE id = ?", ps -> ps.setInt(1, id));
        return trouves.isEmpty() ? Optional.empty() : Optional.of(trouves.get(0));
    }

    @Override
    public List<Lot> trouverParProduit(int produitId) {
        return requete("SELECT " + COLONNES + " FROM lot WHERE produit_id = ? "
                + "ORDER BY date_peremption ASC, id ASC", ps -> ps.setInt(1, produitId));
    }

    @Override
    public List<Lot> trouverParApprovisionnement(int approvisionnementId) {
        return requete("SELECT " + COLONNES + " FROM lot WHERE approvisionnement_id = ? "
                + "ORDER BY id ASC", ps -> ps.setInt(1, approvisionnementId));
    }

    @Override
    public List<Lot> trouverDisponiblesFefo(int produitId, LocalDate aujourdhui) {
        if (aujourdhui == null) {
            throw new IllegalArgumentException("La date du jour est obligatoire.");
        }
        // dates en texte ISO : la comparaison de texte suit l'ordre chronologique
        return requete("SELECT " + COLONNES + " FROM lot WHERE produit_id = ? AND quantite_disponible > 0 "
                + "AND date_peremption >= ? ORDER BY date_peremption ASC, id ASC", ps -> {
                    ps.setInt(1, produitId);
                    ps.setString(2, aujourdhui.toString());
                });
    }

    @Override
    public boolean retirerQuantite(int lotId, int qte) {
        if (qte <= 0) {
            return false;
        }
        // UNE seule instruction : le retrait n'a lieu que si le stock du lot est
        // suffisant (atomique)
        String sql = "UPDATE lot SET quantite_disponible = quantite_disponible - ? "
                + "WHERE id = ? AND quantite_disponible >= ?";
        return modifier(sql, ps -> {
            ps.setInt(1, qte);
            ps.setInt(2, lotId);
            ps.setInt(3, qte);
        });
    }

    @Override
    public boolean ajouterQuantite(int lotId, int qte) {
        if (qte <= 0) {
            return false;
        }
        // UNE seule instruction : on ne depasse jamais la quantite initiale (RG-24)
        String sql = "UPDATE lot SET quantite_disponible = quantite_disponible + ? "
                + "WHERE id = ? AND quantite_disponible + ? <= quantite_initiale";
        return modifier(sql, ps -> {
            ps.setInt(1, qte);
            ps.setInt(2, lotId);
            ps.setInt(3, qte);
        });
    }

    @Override
    public List<Lot> listerAvecQuantitePositive() {
        return requete("SELECT " + COLONNES + " FROM lot WHERE quantite_disponible > 0 "
                + "ORDER BY date_peremption ASC, id ASC", ps -> {
                });
    }

    // ---------- outils prives ----------

    // remplit les "?" d'une requete
    @FunctionalInterface
    // interface locale ayyant une seule meth abstraite
    private interface Remplisseur {
        void remplir(PreparedStatement ps) throws SQLException; // pour pouvoir executer les ps.setint sans avoir besoin
                                                                // de
    }

    private List<Lot> requete(String sql, Remplisseur remplisseur) {
        List<Lot> lots = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            remplisseur.remplir(ps);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lots.add(lire(rs));
                }
            }
        } catch (SQLException e) {
            throw convertir(e, "lecture des lots");
        }
        return lots;
    }

    // true si exactement une ligne a ete modifiee
    private boolean modifier(String sql, Remplisseur remplisseur) {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            remplisseur.remplir(ps);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw convertir(e, "modification d'une quantité");
        }
    }

    private boolean numeroDejaUtilise(Lot lot) throws SQLException {
        String sql = "SELECT 1 FROM lot WHERE produit_id = ? AND numero_lot = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, lot.getProduitId());
            ps.setString(2, lot.getNumeroLot());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // une ligne SQL -> un objet Lot (texte ISO -> LocalDate)
    private Lot lire(ResultSet rs) throws SQLException {
        return new Lot(
                rs.getInt("id"),
                rs.getInt("approvisionnement_id"),
                rs.getInt("produit_id"),
                rs.getString("numero_lot"),
                LocalDate.parse(rs.getString("date_peremption")),
                rs.getInt("quantite_initiale"),
                rs.getInt("quantite_disponible"));
    }

    // les services ne doivent pas connaitre JDBC : on convertit SQLException en
    // erreur non verifiee
    // - contrainte violee (CHECK, UNIQUE, cle etrangere...) -> donnees invalides
    // (IllegalArgumentException)
    // - tout le reste (disque, verrou, connexion fermee...) -> erreur technique
    // (IllegalStateException)
    private RuntimeException convertir(SQLException e, String operation) {
        String message = e.getMessage() == null ? "" : e.getMessage();
        if (message.toLowerCase().contains("constraint")) {
            return new IllegalArgumentException("Données invalides (" + operation + ") : " + message, e);
        }
        return new IllegalStateException("Erreur de base de données (" + operation + ") : " + message, e);
    }
}
