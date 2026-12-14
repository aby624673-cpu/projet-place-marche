package com.placemarche.dao;

import com.placemarche.modele.Avis;
import com.placemarche.modele.ContexteAvis;
import com.placemarche.modele.StatutSousCommande;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public class AvisDaoJdbc implements AvisDao {

    @Override
    public Optional<ContexteAvis> contexteLigne(Connection conn, long ligneCommandeId) throws SQLException {
        String sql = "SELECT lc.id, c.client_id, lc.offre_id, sc.statut FROM ligne_commande lc "
                + "JOIN sous_commande sc ON sc.id = lc.sous_commande_id "
                + "JOIN commande c ON c.id = sc.commande_id WHERE lc.id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, ligneCommandeId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new ContexteAvis(rs.getLong(1), rs.getLong(2), rs.getLong(3),
                        StatutSousCommande.valueOf(rs.getString(4))));
            }
        }
    }

    @Override
    public boolean existePourLigne(Connection conn, long ligneCommandeId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM avis WHERE ligne_commande_id = ?")) {
            ps.setLong(1, ligneCommandeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    @Override
    public Avis creer(Connection conn, long ligneCommandeId, long utilisateurId, long offreId, int note,
                      String commentaire) throws SQLException {
        String sql = "INSERT INTO avis (ligne_commande_id, utilisateur_id, offre_id, note, commentaire) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, ligneCommandeId);
            ps.setLong(2, utilisateurId);
            ps.setLong(3, offreId);
            ps.setInt(4, note);
            ps.setString(5, commentaire);
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                cles.next();
                return new Avis(cles.getLong(1), ligneCommandeId, utilisateurId, null, offreId, note, commentaire,
                        java.time.LocalDateTime.now());
            }
        }
    }

    @Override
    public List<Avis> parProduit(Connection conn, long produitId, int limite, int decalage) throws SQLException {
        String sql = "SELECT a.id, a.ligne_commande_id, a.utilisateur_id, u.nom, a.offre_id, a.note, a.commentaire, "
                + "a.date_avis FROM avis a JOIN offre o ON o.id = a.offre_id "
                + "JOIN utilisateur u ON u.id = a.utilisateur_id WHERE o.produit_id = ? "
                + "ORDER BY a.date_avis DESC, a.id DESC LIMIT ? OFFSET ?";
        List<Avis> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, produitId);
            ps.setInt(2, limite);
            ps.setInt(3, decalage);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(new Avis(rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getString(4),
                            rs.getLong(5), rs.getInt(6), rs.getString(7), rs.getTimestamp(8).toLocalDateTime()));
                }
            }
        }
        return resultat;
    }

    @Override
    public Set<Long> ligneIdsAvisees(Connection conn, long clientId) throws SQLException {
        Set<Long> ids = new HashSet<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT ligne_commande_id FROM avis WHERE utilisateur_id = ?")) {
            ps.setLong(1, clientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong(1));
                }
            }
        }
        return ids;
    }
}
