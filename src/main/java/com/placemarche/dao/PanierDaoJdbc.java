package com.placemarche.dao;

import com.placemarche.modele.EtatOffre;
import com.placemarche.modele.LignePanier;
import com.placemarche.modele.Offre;
import com.placemarche.modele.Panier;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PanierDaoJdbc implements PanierDao {

    @Override
    public Optional<Panier> trouverParUtilisateur(Connection conn, long utilisateurId) throws SQLException {
        String sql = "SELECT id, utilisateur_id, date_maj FROM panier WHERE utilisateur_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, utilisateurId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                Panier panier = new Panier(rs.getLong("utilisateur_id"));
                panier.setId(rs.getLong("id"));
                Timestamp maj = rs.getTimestamp("date_maj");
                if (maj != null) {
                    panier.setDateMaj(maj.toLocalDateTime());
                }
                return Optional.of(panier);
            }
        }
    }

    @Override
    public Panier creer(Connection conn, long utilisateurId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO panier (utilisateur_id) VALUES (?)")) {
            ps.setLong(1, utilisateurId);
            ps.executeUpdate();
        }
        return trouverParUtilisateur(conn, utilisateurId).orElseThrow();
    }

    @Override
    public List<LignePanier> trouverLignes(Connection conn, long panierId) throws SQLException {
        String sql = "SELECT lp.id AS ligne_id, lp.panier_id, lp.quantite, "
                + "o.id AS offre_id, o.produit_id, o.boutique_id, o.etat, o.prix, o.stock_physique, "
                + "o.stock_reserve, o.seuil_alerte, o.actif, o.version, o.date_creation "
                + "FROM ligne_panier lp JOIN offre o ON o.id = lp.offre_id "
                + "WHERE lp.panier_id = ? ORDER BY lp.id";
        List<LignePanier> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, panierId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(mapperLigne(rs));
                }
            }
        }
        return resultat;
    }

    @Override
    public void ajouterLigne(Connection conn, long panierId, long offreId, int quantite) throws SQLException {
        String sql = "INSERT INTO ligne_panier (panier_id, offre_id, quantite) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, panierId);
            ps.setLong(2, offreId);
            ps.setInt(3, quantite);
            ps.executeUpdate();
        }
    }

    @Override
    public void modifierQuantite(Connection conn, long panierId, long offreId, int quantite)
            throws SQLException {
        String sql = "UPDATE ligne_panier SET quantite = ? WHERE panier_id = ? AND offre_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, quantite);
            ps.setLong(2, panierId);
            ps.setLong(3, offreId);
            ps.executeUpdate();
        }
    }

    @Override
    public boolean supprimerLigne(Connection conn, long panierId, long offreId) throws SQLException {
        String sql = "DELETE FROM ligne_panier WHERE panier_id = ? AND offre_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, panierId);
            ps.setLong(2, offreId);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public void vider(Connection conn, long panierId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM ligne_panier WHERE panier_id = ?")) {
            ps.setLong(1, panierId);
            ps.executeUpdate();
        }
    }

    @Override
    public void toucher(Connection conn, long panierId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE panier SET date_maj = CURRENT_TIMESTAMP WHERE id = ?")) {
            ps.setLong(1, panierId);
            ps.executeUpdate();
        }
    }

    private LignePanier mapperLigne(ResultSet rs) throws SQLException {
        Offre offre = new Offre();
        offre.setId(rs.getLong("offre_id"));
        offre.setProduitId(rs.getLong("produit_id"));
        offre.setBoutiqueId(rs.getLong("boutique_id"));
        offre.setEtat(EtatOffre.valueOf(rs.getString("etat")));
        offre.setPrix(rs.getBigDecimal("prix"));
        offre.setStockPhysique(rs.getInt("stock_physique"));
        offre.setStockReserve(rs.getInt("stock_reserve"));
        offre.setSeuilAlerte(rs.getInt("seuil_alerte"));
        offre.setActif(rs.getBoolean("actif"));
        offre.setVersion(rs.getInt("version"));
        Timestamp creation = rs.getTimestamp("date_creation");
        if (creation != null) {
            offre.setDateCreation(creation.toLocalDateTime());
        }

        LignePanier ligne = new LignePanier();
        ligne.setId(rs.getLong("ligne_id"));
        ligne.setPanierId(rs.getLong("panier_id"));
        ligne.setQuantite(rs.getInt("quantite"));
        ligne.setOffre(offre);          // renseigne aussi offreId
        return ligne;
    }
}
