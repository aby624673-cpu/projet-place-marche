package com.placemarche.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class CommissionDaoJdbc implements CommissionDao {

    @Override
    public TauxDisponibles lireTaux(Connection conn, long offreId) throws SQLException {
        String sql = "SELECT b.taux_commission AS taux_boutique, c.taux_commission AS taux_categorie "
                + "FROM offre o "
                + "JOIN boutique b ON b.id = o.boutique_id "
                + "JOIN produit p ON p.id = o.produit_id "
                + "JOIN categorie c ON c.id = p.categorie_id "
                + "WHERE o.id = ?";
        BigDecimal boutique;
        BigDecimal categorie;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, offreId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalStateException("Offre introuvable : " + offreId);
                }
                boutique = rs.getBigDecimal("taux_boutique");
                categorie = rs.getBigDecimal("taux_categorie");
            }
        }
        return new TauxDisponibles(boutique, categorie, lireTauxParDefaut(conn));
    }

    private BigDecimal lireTauxParDefaut(Connection conn) throws SQLException {
        String sql = "SELECT valeur FROM parametre_plateforme WHERE cle = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "taux_commission_defaut");
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    try {
                        return new BigDecimal(rs.getString(1).trim());
                    } catch (NumberFormatException e) {
                        return null;
                    }
                }
                return null;
            }
        }
    }
}
