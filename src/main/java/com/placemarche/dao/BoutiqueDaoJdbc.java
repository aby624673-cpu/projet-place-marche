package com.placemarche.dao;

import com.placemarche.modele.Boutique;
import com.placemarche.modele.StatutBoutique;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class BoutiqueDaoJdbc implements BoutiqueDao {

    private static final String COLONNES = "id, proprietaire_id, nom, description, "
            + "coordonnees_reversement, statut, taux_commission, date_creation";

    @Override
    public Boutique creer(Connection conn, Boutique b) throws SQLException {
        String sql = "INSERT INTO boutique (proprietaire_id, nom, description, coordonnees_reversement) "
                + "VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, b.getProprietaireId());
            ps.setString(2, b.getNom());
            ps.setString(3, b.getDescription());
            ps.setString(4, b.getCoordonneesReversement());
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                if (cles.next()) {
                    b.setId(cles.getLong(1));
                }
            }
        }
        return trouverParId(conn, b.getId()).orElse(b);
    }

    @Override
    public Optional<Boutique> trouverParId(Connection conn, long id) throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM boutique WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapper(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<Boutique> trouverParProprietaire(Connection conn, long proprietaireId) throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM boutique WHERE proprietaire_id = ? "
                + "ORDER BY date_creation DESC";
        List<Boutique> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, proprietaireId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(mapper(rs));
                }
            }
        }
        return resultat;
    }

    @Override
    public List<Boutique> trouverParStatut(Connection conn, StatutBoutique statut) throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM boutique WHERE statut = ? ORDER BY date_creation";
        List<Boutique> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, statut.name());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(mapper(rs));
                }
            }
        }
        return resultat;
    }

    @Override
    public boolean existeParNom(Connection conn, String nom) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM boutique WHERE nom = ?")) {
            ps.setString(1, nom);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    @Override
    public void changerStatut(Connection conn, long id, StatutBoutique statut) throws SQLException {
        com.placemarche.util.CachesCatalogue.marquerModification();
        try (PreparedStatement ps = conn.prepareStatement("UPDATE boutique SET statut = ? WHERE id = ?")) {
            ps.setString(1, statut.name());
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    @Override
    public int desactiverOffres(Connection conn, long boutiqueId) throws SQLException {
        com.placemarche.util.CachesCatalogue.marquerModification();
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE offre SET actif = FALSE WHERE boutique_id = ?")) {
            ps.setLong(1, boutiqueId);
            return ps.executeUpdate();
        }
    }

    private Boutique mapper(ResultSet rs) throws SQLException {
        Boutique b = new Boutique();
        b.setId(rs.getLong("id"));
        b.setProprietaireId(rs.getLong("proprietaire_id"));
        b.setNom(rs.getString("nom"));
        b.setDescription(rs.getString("description"));
        b.setCoordonneesReversement(rs.getString("coordonnees_reversement"));
        b.setStatut(StatutBoutique.valueOf(rs.getString("statut")));
        b.setTauxCommission(rs.getBigDecimal("taux_commission"));   // null si pas de taux propre
        Timestamp creation = rs.getTimestamp("date_creation");
        if (creation != null) {
            b.setDateCreation(creation.toLocalDateTime());
        }
        return b;
    }

    @Override
    public void changerTaux(Connection conn, long id, java.math.BigDecimal taux) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("UPDATE boutique SET taux_commission = ? WHERE id = ?")) {
            ps.setBigDecimal(1, taux);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }
}
