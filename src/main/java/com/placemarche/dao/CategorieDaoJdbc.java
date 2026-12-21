package com.placemarche.dao;

import com.placemarche.modele.Categorie;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CategorieDaoJdbc implements CategorieDao {

    private static final String COLONNES = "id, parent_id, nom, taux_commission";

    @Override
    public Categorie creer(Connection conn, Categorie c) throws SQLException {
        com.placemarche.util.CachesCatalogue.marquerModification();
        String sql = "INSERT INTO categorie (parent_id, nom, taux_commission) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            if (c.getParentId() == null) {
                ps.setNull(1, Types.BIGINT);
            } else {
                ps.setLong(1, c.getParentId());
            }
            ps.setString(2, c.getNom());
            ps.setBigDecimal(3, c.getTauxCommission());   // null accepté : pas de taux propre
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                if (cles.next()) {
                    c.setId(cles.getLong(1));
                }
            }
        }
        return c;
    }

    @Override
    public Optional<Categorie> trouverParId(Connection conn, long id) throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM categorie WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapper(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<Categorie> trouverToutes(Connection conn) throws SQLException {
        return lister(conn, "SELECT " + COLONNES + " FROM categorie ORDER BY nom", null);
    }

    @Override
    public List<Categorie> trouverEnfants(Connection conn, Long parentId) throws SQLException {
        if (parentId == null) {
            return lister(conn, "SELECT " + COLONNES + " FROM categorie WHERE parent_id IS NULL ORDER BY nom", null);
        }
        return lister(conn, "SELECT " + COLONNES + " FROM categorie WHERE parent_id = ? ORDER BY nom", parentId);
    }

    @Override
    public void modifier(Connection conn, Categorie c) throws SQLException {
        com.placemarche.util.CachesCatalogue.marquerModification();
        String sql = "UPDATE categorie SET nom = ?, taux_commission = ?, parent_id = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.getNom());
            ps.setBigDecimal(2, c.getTauxCommission());
            if (c.getParentId() == null) {
                ps.setNull(3, java.sql.Types.BIGINT);
            } else {
                ps.setLong(3, c.getParentId());
            }
            ps.setLong(4, c.getId());
            ps.executeUpdate();
        }
    }

    @Override
    public void supprimer(Connection conn, long id) throws SQLException {
        com.placemarche.util.CachesCatalogue.marquerModification();
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM categorie WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    private List<Categorie> lister(Connection conn, String sql, Long parametre) throws SQLException {
        List<Categorie> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (parametre != null) {
                ps.setLong(1, parametre);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(mapper(rs));
                }
            }
        }
        return resultat;
    }

    private Categorie mapper(ResultSet rs) throws SQLException {
        Categorie c = new Categorie();
        c.setId(rs.getLong("id"));
        long parent = rs.getLong("parent_id");
        c.setParentId(rs.wasNull() ? null : parent);
        c.setNom(rs.getString("nom"));
        c.setTauxCommission(rs.getBigDecimal("taux_commission"));
        return c;
    }
}
