package com.placemarche.dao;

import com.placemarche.modele.Produit;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ProduitDaoJdbc implements ProduitDao {

    private static final String COLONNES = "id, categorie_id, nom, description, marque, date_creation";

    @Override
    public Produit creer(Connection conn, Produit p) throws SQLException {
        com.placemarche.util.CachesCatalogue.marquerModification();
        String sql = "INSERT INTO produit (categorie_id, nom, description, marque) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, p.getCategorieId());
            ps.setString(2, p.getNom());
            ps.setString(3, p.getDescription());
            ps.setString(4, p.getMarque());
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                if (cles.next()) {
                    p.setId(cles.getLong(1));
                }
            }
        }
        return trouverParId(conn, p.getId()).orElse(p);
    }

    @Override
    public Optional<Produit> trouverParId(Connection conn, long id) throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM produit WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapper(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<Produit> trouverParCategorie(Connection conn, long categorieId, int limite, int decalage)
            throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM produit WHERE categorie_id = ? "
                + "ORDER BY date_creation DESC, id DESC LIMIT ? OFFSET ?";
        List<Produit> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, categorieId);
            ps.setInt(2, limite);
            ps.setInt(3, decalage);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(mapper(rs));
                }
            }
        }
        return resultat;
    }

    private Produit mapper(ResultSet rs) throws SQLException {
        Produit p = new Produit();
        p.setId(rs.getLong("id"));
        p.setCategorieId(rs.getLong("categorie_id"));
        p.setNom(rs.getString("nom"));
        p.setDescription(rs.getString("description"));
        p.setMarque(rs.getString("marque"));
        Timestamp creation = rs.getTimestamp("date_creation");
        if (creation != null) {
            p.setDateCreation(creation.toLocalDateTime());
        }
        return p;
    }

    @Override
    public void modifier(Connection conn, long id, long categorieId, String nom, String description, String marque)
            throws SQLException {
        com.placemarche.util.CachesCatalogue.marquerModification();
        String sql = "UPDATE produit SET categorie_id = ?, nom = ?, description = ?, marque = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, categorieId);
            ps.setString(2, nom);
            ps.setString(3, description);
            ps.setString(4, marque);
            ps.setLong(5, id);
            ps.executeUpdate();
        }
    }

    @Override
    public int[] compterOffres(Connection conn, long produitId, long proprietaireId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(b.proprietaire_id = ?), 0), COALESCE(SUM(b.proprietaire_id <> ?), 0) "
                + "FROM offre o JOIN boutique b ON b.id = o.boutique_id WHERE o.produit_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, proprietaireId);
            ps.setLong(2, proprietaireId);
            ps.setLong(3, produitId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new int[]{rs.getInt(1), rs.getInt(2)};
            }
        }
    }
}
