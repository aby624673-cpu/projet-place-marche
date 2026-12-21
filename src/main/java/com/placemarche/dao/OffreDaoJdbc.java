package com.placemarche.dao;

import com.placemarche.modele.EtatOffre;
import com.placemarche.modele.Offre;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class OffreDaoJdbc implements OffreDao {

    private static final String COLONNES = "id, produit_id, boutique_id, etat, prix, stock_physique, "
            + "stock_reserve, seuil_alerte, actif, date_expiration, version, date_creation";

    @Override
    public Offre creer(Connection conn, Offre o) throws SQLException {
        com.placemarche.util.CachesCatalogue.marquerModification();
        String sql = "INSERT INTO offre (produit_id, boutique_id, etat, prix, stock_physique, seuil_alerte, "
                + "date_expiration) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, o.getProduitId());
            ps.setLong(2, o.getBoutiqueId());
            ps.setString(3, o.getEtat().name());
            ps.setBigDecimal(4, o.getPrix());
            ps.setInt(5, o.getStockPhysique());
            ps.setInt(6, o.getSeuilAlerte());
            ps.setDate(7, o.getDateExpiration() == null ? null : java.sql.Date.valueOf(o.getDateExpiration()));
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                if (cles.next()) {
                    o.setId(cles.getLong(1));
                }
            }
        }
        return trouverParId(conn, o.getId()).orElse(o);
    }

    @Override
    public Optional<Offre> trouverParId(Connection conn, long id) throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM offre WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapper(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<Offre> trouverParBoutique(Connection conn, long boutiqueId, int limite, int decalage)
            throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM offre WHERE boutique_id = ? "
                + "ORDER BY id DESC LIMIT ? OFFSET ?";
        List<Offre> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, boutiqueId);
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

    @Override
    public List<Offre> trouverActivesParProduit(Connection conn, long produitId) throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM offre WHERE produit_id = ? AND actif = TRUE "
                + "ORDER BY prix, id";
        List<Offre> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, produitId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(mapper(rs));
                }
            }
        }
        return resultat;
    }

    @Override
    public boolean existe(Connection conn, long boutiqueId, long produitId, EtatOffre etat)
            throws SQLException {
        String sql = "SELECT 1 FROM offre WHERE boutique_id = ? AND produit_id = ? AND etat = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, boutiqueId);
            ps.setLong(2, produitId);
            ps.setString(3, etat.name());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    @Override
    public void changerActif(Connection conn, long id, boolean actif) throws SQLException {
        com.placemarche.util.CachesCatalogue.marquerModification();
        String sql = "UPDATE offre SET actif = ?, version = version + 1 WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, actif);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    @Override
    public void modifierPrix(Connection conn, long id, BigDecimal prix) throws SQLException {
        com.placemarche.util.CachesCatalogue.marquerModification();
        String sql = "UPDATE offre SET prix = ?, version = version + 1 WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, prix);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }
        @Override
    public Optional<Offre> trouverParIdPourMiseAJour(Connection conn, long id) throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM offre WHERE id = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapper(rs)) : Optional.empty();
            }
        }
    }

    // RG-03 : le stock physique ne descend jamais sous le stock réservé
    @Override
    public boolean ajusterStockPhysique(Connection conn, long id, int variation) throws SQLException {
        String sql = "UPDATE offre SET stock_physique = stock_physique + ?, version = version + 1 "
                + "WHERE id = ? AND stock_physique + ? >= stock_reserve";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, variation);
            ps.setLong(2, id);
            ps.setInt(3, variation);
            return ps.executeUpdate() == 1;
        }
    }

    // RG-03 : on ne réserve que ce qui est disponible, sur une offre active
    @Override
    public boolean reserver(Connection conn, long id, int quantite) throws SQLException {
        String sql = "UPDATE offre SET stock_reserve = stock_reserve + ?, version = version + 1 "
                + "WHERE id = ? AND actif = TRUE AND stock_physique - stock_reserve >= ? "
                + "AND (date_expiration IS NULL OR date_expiration > CURRENT_DATE)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, quantite);
            ps.setLong(2, id);
            ps.setInt(3, quantite);
            return ps.executeUpdate() == 1;
        }
    }

    @Override
    public boolean liberer(Connection conn, long id, int quantite) throws SQLException {
        String sql = "UPDATE offre SET stock_reserve = stock_reserve - ?, version = version + 1 "
                + "WHERE id = ? AND stock_reserve >= ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, quantite);
            ps.setLong(2, id);
            ps.setInt(3, quantite);
            return ps.executeUpdate() == 1;
        }
    }

    // EF-14 : au paiement, la réservation devient une sortie définitive
    @Override
    public boolean sortirDuStock(Connection conn, long id, int quantite) throws SQLException {
        String sql = "UPDATE offre SET stock_reserve = stock_reserve - ?, "
                + "stock_physique = stock_physique - ?, version = version + 1 "
                + "WHERE id = ? AND stock_reserve >= ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, quantite);
            ps.setInt(2, quantite);
            ps.setLong(3, id);
            ps.setInt(4, quantite);
            return ps.executeUpdate() == 1;
        }
    }

    @Override
    public List<Offre> trouverSousSeuil(Connection conn, long boutiqueId) throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM offre WHERE boutique_id = ? AND actif = TRUE "
                + "AND stock_physique - stock_reserve < seuil_alerte "
                + "ORDER BY stock_physique - stock_reserve, id";
        List<Offre> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, boutiqueId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(mapper(rs));
                }
            }
        }
        return resultat;
    }

    @Override
    public void modifierDetails(Connection conn, long id, BigDecimal prix, int seuilAlerte,
                                java.time.LocalDate dateExpiration) throws SQLException {
        com.placemarche.util.CachesCatalogue.marquerModification();
        String sql = "UPDATE offre SET prix = ?, seuil_alerte = ?, date_expiration = ?, version = version + 1 "
                + "WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, prix);
            ps.setInt(2, seuilAlerte);
            ps.setDate(3, dateExpiration == null ? null : java.sql.Date.valueOf(dateExpiration));
            ps.setLong(4, id);
            ps.executeUpdate();
        }
    }

    @Override
    public int desactiverExpirees(Connection conn, long boutiqueId) throws SQLException {
        com.placemarche.util.CachesCatalogue.marquerModification();
        String sql = "UPDATE offre SET actif = FALSE, version = version + 1 WHERE boutique_id = ? AND actif = TRUE "
                + "AND date_expiration IS NOT NULL AND date_expiration <= CURRENT_DATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, boutiqueId);
            return ps.executeUpdate();
        }
    }

    private Offre mapper(ResultSet rs) throws SQLException {
        Offre o = new Offre();
        o.setId(rs.getLong("id"));
        o.setProduitId(rs.getLong("produit_id"));
        o.setBoutiqueId(rs.getLong("boutique_id"));
        o.setEtat(EtatOffre.valueOf(rs.getString("etat")));
        o.setPrix(rs.getBigDecimal("prix"));
        o.setStockPhysique(rs.getInt("stock_physique"));
        o.setStockReserve(rs.getInt("stock_reserve"));
        o.setSeuilAlerte(rs.getInt("seuil_alerte"));
        o.setActif(rs.getBoolean("actif"));
        o.setVersion(rs.getInt("version"));
        java.sql.Date expiration = rs.getDate("date_expiration");
        o.setDateExpiration(expiration == null ? null : expiration.toLocalDate());
        Timestamp creation = rs.getTimestamp("date_creation");
        if (creation != null) {
            o.setDateCreation(creation.toLocalDateTime());
        }
        return o;
    }
}