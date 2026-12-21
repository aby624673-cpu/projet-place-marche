package com.placemarche.dao;

import com.placemarche.modele.SousCommande;
import com.placemarche.modele.StatutSousCommande;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SousCommandeDaoJdbc implements SousCommandeDao {

    private static final String COLONNES = "id, commande_id, boutique_id, statut, sous_total, "
            + "total_commission, montant_net";

    @Override
    public SousCommande creer(Connection conn, SousCommande sc) throws SQLException {
        String sql = "INSERT INTO sous_commande (commande_id, boutique_id, statut, sous_total, "
                + "total_commission, montant_net) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, sc.getCommandeId());
            ps.setLong(2, sc.getBoutiqueId());
            ps.setString(3, sc.getStatut().name());
            ps.setBigDecimal(4, sc.getSousTotal());
            ps.setBigDecimal(5, sc.getTotalCommission());
            ps.setBigDecimal(6, sc.getMontantNet());
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                if (cles.next()) {
                    sc.setId(cles.getLong(1));
                }
            }
        }
        return sc;
    }

    @Override
    public List<SousCommande> trouverParCommande(Connection conn, long commandeId) throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM sous_commande WHERE commande_id = ? ORDER BY id";
        return lister(conn, sql, commandeId, null, null);
    }

    @Override
    public List<SousCommande> trouverParBoutique(Connection conn, long boutiqueId, int limite, int decalage)
            throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM sous_commande WHERE boutique_id = ? "
                + "ORDER BY id DESC LIMIT ? OFFSET ?";
        return lister(conn, sql, boutiqueId, limite, decalage);
    }

    @Override
    public void changerStatutParCommande(Connection conn, long commandeId, StatutSousCommande statut)
            throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE sous_commande SET statut = ? WHERE commande_id = ?")) {
            ps.setString(1, statut.name());
            ps.setLong(2, commandeId);
            ps.executeUpdate();
        }
    }

    @Override
    public Optional<SousCommande> trouverParId(Connection conn, long id) throws SQLException {
        List<SousCommande> l = lister(conn, "SELECT " + COLONNES + " FROM sous_commande WHERE id = ?", id, null, null);
        return l.isEmpty() ? Optional.empty() : Optional.of(l.get(0));
    }

    @Override
    public Optional<SousCommande> trouverParIdPourMiseAJour(Connection conn, long id) throws SQLException {
        List<SousCommande> l = lister(conn, "SELECT " + COLONNES + " FROM sous_commande WHERE id = ? FOR UPDATE",
                id, null, null);
        return l.isEmpty() ? Optional.empty() : Optional.of(l.get(0));
    }

    @Override
    public void changerStatut(Connection conn, long id, StatutSousCommande statut) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("UPDATE sous_commande SET statut = ? WHERE id = ?")) {
            ps.setString(1, statut.name());
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    private List<SousCommande> lister(Connection conn, String sql, long identifiant, Integer limite,
                                      Integer decalage) throws SQLException {
        List<SousCommande> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, identifiant);
            if (limite != null) {
                ps.setInt(2, limite);
                ps.setInt(3, decalage);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    SousCommande sc = new SousCommande();
                    sc.setId(rs.getLong("id"));
                    sc.setCommandeId(rs.getLong("commande_id"));
                    sc.setBoutiqueId(rs.getLong("boutique_id"));
                    sc.setStatut(StatutSousCommande.valueOf(rs.getString("statut")));
                    sc.setSousTotal(rs.getBigDecimal("sous_total"));
                    sc.setTotalCommission(rs.getBigDecimal("total_commission"));
                    sc.setMontantNet(rs.getBigDecimal("montant_net"));
                    resultat.add(sc);
                }
            }
        }
        return resultat;
    }
}
