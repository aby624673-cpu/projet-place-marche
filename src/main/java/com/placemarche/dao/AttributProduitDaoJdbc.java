package com.placemarche.dao;

import com.placemarche.modele.AttributProduit;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class AttributProduitDaoJdbc implements AttributProduitDao {

    @Override
    public AttributProduit creer(Connection conn, AttributProduit a) throws SQLException {
        com.placemarche.util.CachesCatalogue.marquerModification();
        String sql = "INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, a.getProduitId());
            ps.setString(2, a.getNom());
            ps.setString(3, a.getValeur());
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                if (cles.next()) {
                    a.setId(cles.getLong(1));
                }
            }
        }
        return a;
    }

    @Override
    public List<AttributProduit> trouverParProduit(Connection conn, long produitId) throws SQLException {
        String sql = "SELECT id, produit_id, nom, valeur FROM attribut_produit WHERE produit_id = ? ORDER BY nom";
        List<AttributProduit> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, produitId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    AttributProduit a = new AttributProduit();
                    a.setId(rs.getLong("id"));
                    a.setProduitId(rs.getLong("produit_id"));
                    a.setNom(rs.getString("nom"));
                    a.setValeur(rs.getString("valeur"));
                    resultat.add(a);
                }
            }
        }
        return resultat;
    }

    @Override
    public void supprimerParProduit(Connection conn, long produitId) throws SQLException {
        com.placemarche.util.CachesCatalogue.marquerModification();
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM attribut_produit WHERE produit_id = ?")) {
            ps.setLong(1, produitId);
            ps.executeUpdate();
        }
    }
}
