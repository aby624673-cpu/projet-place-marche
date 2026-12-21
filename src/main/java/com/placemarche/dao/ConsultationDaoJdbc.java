package com.placemarche.dao;

import com.placemarche.modele.EtatOffre;
import com.placemarche.modele.LigneVue;
import com.placemarche.modele.Offre;
import com.placemarche.modele.OffreProduit;
import com.placemarche.modele.SousCommandeVue;
import com.placemarche.modele.StatutSousCommande;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ConsultationDaoJdbc implements ConsultationDao {

    private static final String SELECT_LIGNES = "SELECT lc.id, lc.sous_commande_id, sc.boutique_id, b.nom, "
            + "lc.offre_id, o.produit_id, p.nom, o.etat, lc.quantite, lc.prix_unitaire, lc.taux_commission, "
            + "lc.commission, lc.montant_net FROM ligne_commande lc "
            + "JOIN sous_commande sc ON sc.id = lc.sous_commande_id "
            + "JOIN boutique b ON b.id = sc.boutique_id JOIN offre o ON o.id = lc.offre_id "
            + "JOIN produit p ON p.id = o.produit_id ";

    private static final String SELECT_SC = "SELECT sc.id, sc.commande_id, c.numero, c.date_creation, c.client_id, "
            + "u.nom, sc.boutique_id, b.nom, sc.statut, sc.sous_total, sc.total_commission, sc.montant_net "
            + "FROM sous_commande sc JOIN commande c ON c.id = sc.commande_id "
            + "JOIN utilisateur u ON u.id = c.client_id JOIN boutique b ON b.id = sc.boutique_id ";

    @Override
    public List<LigneVue> lignesDeCommande(Connection conn, long commandeId) throws SQLException {
        return lignes(conn, SELECT_LIGNES + "WHERE sc.commande_id = ? ORDER BY sc.id, lc.id", commandeId);
    }

    @Override
    public List<LigneVue> lignesDeSousCommande(Connection conn, long sousCommandeId) throws SQLException {
        return lignes(conn, SELECT_LIGNES + "WHERE lc.sous_commande_id = ? ORDER BY lc.id", sousCommandeId);
    }

    @Override
    public Optional<SousCommandeVue> sousCommande(Connection conn, long sousCommandeId) throws SQLException {
        List<SousCommandeVue> l = vues(conn, SELECT_SC + "WHERE sc.id = ?", ps -> ps.setLong(1, sousCommandeId));
        return l.isEmpty() ? Optional.empty() : Optional.of(l.get(0));
    }

    @Override
    public List<SousCommandeVue> sousCommandesDeBoutique(Connection conn, long boutiqueId,
                                                         StatutSousCommande statut, int limite, int decalage)
            throws SQLException {
        String filtre = statut == null ? "" : "AND sc.statut = ? ";
        String sql = SELECT_SC + "WHERE sc.boutique_id = ? " + filtre + "ORDER BY sc.id DESC LIMIT ? OFFSET ?";
        return vues(conn, sql, ps -> {
            int i = 1;
            ps.setLong(i++, boutiqueId);
            if (statut != null) {
                ps.setString(i++, statut.name());
            }
            ps.setInt(i++, limite);
            ps.setInt(i, decalage);
        });
    }

    @Override
    public List<SousCommandeVue> sousCommandesDeCommande(Connection conn, long commandeId) throws SQLException {
        return vues(conn, SELECT_SC + "WHERE sc.commande_id = ? ORDER BY sc.id", ps -> ps.setLong(1, commandeId));
    }

    @Override
    public List<OffreProduit> offresDeBoutique(Connection conn, long boutiqueId, int limite, int decalage)
            throws SQLException {
        String sql = "SELECT o.id, o.produit_id, o.boutique_id, o.etat, o.prix, o.stock_physique, o.stock_reserve, "
                + "o.seuil_alerte, o.actif, o.version, o.date_creation, p.nom, o.date_expiration FROM offre o "
                + "JOIN produit p ON p.id = o.produit_id WHERE o.boutique_id = ? "
                + "ORDER BY o.id DESC LIMIT ? OFFSET ?";
        List<OffreProduit> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, boutiqueId);
            ps.setInt(2, limite);
            ps.setInt(3, decalage);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(offreProduit(rs));
                }
            }
        }
        return resultat;
    }

    @Override
    public List<OffreProduit> offresExpirant(Connection conn, long boutiqueId, java.time.LocalDate jusquAu)
            throws SQLException {
        String sql = "SELECT o.id, o.produit_id, o.boutique_id, o.etat, o.prix, o.stock_physique, o.stock_reserve, "
                + "o.seuil_alerte, o.actif, o.version, o.date_creation, p.nom, o.date_expiration FROM offre o "
                + "JOIN produit p ON p.id = o.produit_id WHERE o.boutique_id = ? AND o.actif = TRUE "
                + "AND o.date_expiration IS NOT NULL AND o.date_expiration <= ? ORDER BY o.date_expiration, o.id LIMIT 200";
        List<OffreProduit> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, boutiqueId);
            ps.setDate(2, java.sql.Date.valueOf(jusquAu));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(offreProduit(rs));
                }
            }
        }
        return resultat;
    }

    private OffreProduit offreProduit(ResultSet rs) throws SQLException {
        Offre o = new Offre();
        o.setId(rs.getLong(1));
        o.setProduitId(rs.getLong(2));
        o.setBoutiqueId(rs.getLong(3));
        o.setEtat(EtatOffre.valueOf(rs.getString(4)));
        o.setPrix(rs.getBigDecimal(5));
        o.setStockPhysique(rs.getInt(6));
        o.setStockReserve(rs.getInt(7));
        o.setSeuilAlerte(rs.getInt(8));
        o.setActif(rs.getBoolean(9));
        o.setVersion(rs.getInt(10));
        o.setDateCreation(rs.getTimestamp(11).toLocalDateTime());
        java.sql.Date expiration = rs.getDate(13);
        o.setDateExpiration(expiration == null ? null : expiration.toLocalDate());
        return new OffreProduit(o, rs.getString(12));
    }

    @FunctionalInterface
    private interface Remplisseur {
        void remplir(PreparedStatement ps) throws SQLException;
    }

    private List<SousCommandeVue> vues(Connection conn, String sql, Remplisseur remplisseur) throws SQLException {
        List<SousCommandeVue> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            remplisseur.remplir(ps);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(new SousCommandeVue(rs.getLong(1), rs.getLong(2), rs.getString(3),
                            rs.getTimestamp(4).toLocalDateTime(), rs.getLong(5), rs.getString(6), rs.getLong(7),
                            rs.getString(8), StatutSousCommande.valueOf(rs.getString(9)), rs.getBigDecimal(10),
                            rs.getBigDecimal(11), rs.getBigDecimal(12)));
                }
            }
        }
        return resultat;
    }

    private List<LigneVue> lignes(Connection conn, String sql, long identifiant) throws SQLException {
        List<LigneVue> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, identifiant);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(new LigneVue(rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getString(4),
                            rs.getLong(5), rs.getLong(6), rs.getString(7), EtatOffre.valueOf(rs.getString(8)),
                            rs.getInt(9), rs.getBigDecimal(10), rs.getBigDecimal(11), rs.getBigDecimal(12),
                            rs.getBigDecimal(13)));
                }
            }
        }
        return resultat;
    }
}
