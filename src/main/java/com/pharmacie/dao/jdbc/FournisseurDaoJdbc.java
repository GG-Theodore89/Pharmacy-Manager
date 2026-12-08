package com.pharmacie.dao.jdbc;

import com.pharmacie.dao.FournisseurDao;
import com.pharmacie.model.Fournisseur;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class FournisseurDaoJdbc implements FournisseurDao {

    private static final String COLONNES = "id, nom, telephone, email, adresse, actif";

    private final Connection connection;   // on ne la ferme jamais ici

    public FournisseurDaoJdbc(Connection connection) {
        this.connection = connection;
    }

    @Override
    public Fournisseur enregistrer(Fournisseur f) {
        String sql = "INSERT INTO fournisseur (nom, telephone, email, adresse, actif) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, f.getNom());
            ps.setString(2, f.getTelephone());
            ps.setString(3, f.getEmail());
            ps.setString(4, f.getAdresse());
            ps.setInt(5, f.isActif() ? 1 : 0);          
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                if (cles.next()) {
                    f.setId(cles.getInt(1));
                }
            }
            return f;
        } catch (SQLException e) {
            throw new RuntimeException("Erreur à l'enregistrement du fournisseur", e);
        }
    }

    @Override
    public List<Fournisseur> lister() {
        String sql = "SELECT " + COLONNES + " FROM fournisseur ORDER BY nom COLLATE NOCASE";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return lire(rs);
        } catch (SQLException e) {
            throw new RuntimeException("Erreur à la lecture des fournisseurs", e);
        }
    }

    @Override
    public Optional<Fournisseur> trouverParId(int id) {
        String sql = "SELECT " + COLONNES + " FROM fournisseur WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(versFournisseur(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erreur à la lecture du fournisseur " + id, e);
        }
    }

    @Override
    public Optional<Fournisseur> trouverParNom(String nom) {
        if (nom == null) {
            return Optional.empty();
        }
        String sql = "SELECT " + COLONNES + " FROM fournisseur WHERE nom = ? COLLATE NOCASE";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, nom.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(versFournisseur(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erreur à la recherche du fournisseur « " + nom + " »", e);
        }
    }

    @Override
    public void mettreAJour(Fournisseur f) {
        String sql = "UPDATE fournisseur SET nom = ?, telephone = ?, email = ?, adresse = ?, actif = ? WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, f.getNom());
            ps.setString(2, f.getTelephone());
            ps.setString(3, f.getEmail());
            ps.setString(4, f.getAdresse());
            ps.setInt(5, f.isActif() ? 1 : 0);
            ps.setInt(6, f.getId());
            if (ps.executeUpdate() == 0) {
                throw new IllegalArgumentException("Fournisseur introuvable : " + f.getId());
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erreur à la mise à jour du fournisseur " + f.getId(), e);
        }
    }

    @Override
    public List<Fournisseur> rechercher(String texte) {
        String t = (texte == null) ? "" : texte.trim();
        String sql = "SELECT " + COLONNES + " FROM fournisseur WHERE nom LIKE ? ORDER BY nom COLLATE NOCASE";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, "%" + t + "%");
            try (ResultSet rs = ps.executeQuery()) {
                return lire(rs);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erreur à la recherche de fournisseurs", e);
        }
    }

    private List<Fournisseur> lire(ResultSet rs) throws SQLException {
        List<Fournisseur> resultat = new ArrayList<>();
        while (rs.next()) {
            resultat.add(versFournisseur(rs));
        }
        return resultat;
    }

    private Fournisseur versFournisseur(ResultSet rs) throws SQLException {
        Fournisseur f = new Fournisseur(
                rs.getString("nom"),
                rs.getString("telephone"),
                rs.getString("email"),
                rs.getString("adresse"));
        f.setId(rs.getInt("id"));
        f.setActif(rs.getInt("actif") == 1);            
        return f;
    }
}