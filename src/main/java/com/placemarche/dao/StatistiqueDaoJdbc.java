package com.placemarche.dao;

import com.placemarche.modele.LigneReleve;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class StatistiqueDaoJdbc implements StatistiqueDao {

    private static final String PAYEES = "sc.statut IN ('PAYEE','EN_PREPARATION','EXPEDIEE','LIVREE')";

    @Override
    public List<LigneReleve> lignesReleve(Connection conn, long boutiqueId, LocalDateTime debut,
                                          LocalDateTime finExclue, int limite) throws SQLException {
        String sql = "SELECT c.numero, c.date_creation, p.nom, lc.quantite, lc.prix_unitaire * lc.quantite, "
                + "lc.commission, lc.montant_net FROM ligne_commande lc "
                + "JOIN sous_commande sc ON sc.id = lc.sous_commande_id JOIN commande c ON c.id = sc.commande_id "
                + "JOIN offre o ON o.id = lc.offre_id JOIN produit p ON p.id = o.produit_id "
                + "WHERE sc.boutique_id = ? AND " + PAYEES + " AND c.date_creation >= ? AND c.date_creation < ? "
                + "ORDER BY c.date_creation, lc.id LIMIT ?";
        List<LigneReleve> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, boutiqueId);
            ps.setTimestamp(2, Timestamp.valueOf(debut));
            ps.setTimestamp(3, Timestamp.valueOf(finExclue));
            ps.setInt(4, limite);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(new LigneReleve(rs.getString(1), rs.getTimestamp(2).toLocalDateTime(),
                            rs.getString(3), rs.getInt(4), rs.getBigDecimal(5), rs.getBigDecimal(6),
                            rs.getBigDecimal(7)));
                }
            }
        }
        return resultat;
    }

    @Override
    public long compterSousCommandesATraiter(Connection conn, long boutiqueId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM sous_commande WHERE boutique_id = ? "
                + "AND statut IN ('PAYEE','EN_PREPARATION')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, boutiqueId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    @Override
    public BigDecimal chiffreAffaires(Connection conn, long boutiqueId, LocalDateTime depuis) throws SQLException {
        String sql = "SELECT COALESCE(SUM(sc.sous_total), 0) FROM sous_commande sc "
                + "JOIN commande c ON c.id = sc.commande_id WHERE sc.boutique_id = ? AND " + PAYEES
                + " AND c.date_creation >= ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, boutiqueId);
            ps.setTimestamp(2, Timestamp.valueOf(depuis));
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBigDecimal(1);
            }
        }
    }

    @Override
    public long compterBoutiquesEnAttente(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COUNT(*) FROM boutique WHERE statut = 'EN_ATTENTE'");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getLong(1);
        }
    }

    @Override
    public BigDecimal commissionsPercues(Connection conn, LocalDateTime depuis) throws SQLException {
        String sql = "SELECT COALESCE(SUM(sc.total_commission), 0) FROM sous_commande sc "
                + "JOIN commande c ON c.id = sc.commande_id WHERE " + PAYEES
                + (depuis == null ? "" : " AND c.date_creation >= ?");
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (depuis != null) {
                ps.setTimestamp(1, Timestamp.valueOf(depuis));
            }
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBigDecimal(1);
            }
        }
    }
}
