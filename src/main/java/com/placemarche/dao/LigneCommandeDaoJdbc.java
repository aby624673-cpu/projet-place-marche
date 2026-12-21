package com.placemarche.dao;

import com.placemarche.modele.LigneCommande;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class LigneCommandeDaoJdbc implements LigneCommandeDao {

    @Override
    public LigneCommande creer(Connection conn, LigneCommande l) throws SQLException {
        String sql = "INSERT INTO ligne_commande (sous_commande_id, offre_id, quantite, prix_unitaire, "
                + "taux_commission, commission, montant_net) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, l.getSousCommandeId());
            ps.setLong(2, l.getOffreId());
            ps.setInt(3, l.getQuantite());
            ps.setBigDecimal(4, l.getPrixUnitaire());
            ps.setBigDecimal(5, l.getTauxCommission());
            ps.setBigDecimal(6, l.getCommission());
            ps.setBigDecimal(7, l.getMontantNet());
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                if (cles.next()) {
                    l.setId(cles.getLong(1));
                }
            }
        }
        return l;
    }

    @Override
    public List<LigneCommande> trouverParSousCommandes(Connection conn, List<Long> ids) throws SQLException {
        List<LigneCommande> resultat = new ArrayList<>();
        if (ids.isEmpty()) {
            return resultat;
        }
        // Seuls des marqueurs « ? » sont assemblés ici : aucune valeur n'est concaténée dans le SQL
        String marqueurs = String.join(",", Collections.nCopies(ids.size(), "?"));
        String sql = "SELECT id, sous_commande_id, offre_id, quantite, prix_unitaire, taux_commission, "
                + "commission, montant_net FROM ligne_commande WHERE sous_commande_id IN (" + marqueurs
                + ") ORDER BY id";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < ids.size(); i++) {
                ps.setLong(i + 1, ids.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LigneCommande l = new LigneCommande();
                    l.setId(rs.getLong("id"));
                    l.setSousCommandeId(rs.getLong("sous_commande_id"));
                    l.setOffreId(rs.getLong("offre_id"));
                    l.setQuantite(rs.getInt("quantite"));
                    l.setPrixUnitaire(rs.getBigDecimal("prix_unitaire"));
                    l.setTauxCommission(rs.getBigDecimal("taux_commission"));
                    l.setCommission(rs.getBigDecimal("commission"));
                    l.setMontantNet(rs.getBigDecimal("montant_net"));
                    resultat.add(l);
                }
            }
        }
        return resultat;
    }
}