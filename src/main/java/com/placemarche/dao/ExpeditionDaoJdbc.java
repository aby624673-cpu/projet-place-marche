package com.placemarche.dao;

import com.placemarche.modele.EvenementSuivi;
import com.placemarche.modele.Expedition;
import com.placemarche.modele.StatutSuivi;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ExpeditionDaoJdbc implements ExpeditionDao {

    private static final String COLONNES = "e.id, e.sous_commande_id, e.transporteur, e.numero_suivi, "
            + "e.date_expedition";

    @Override
    public Expedition creer(Connection conn, long sousCommandeId, String transporteur, String numeroSuivi)
            throws SQLException {
        String sql = "INSERT INTO expedition (sous_commande_id, transporteur, numero_suivi) VALUES (?, ?, ?)";
        long id;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, sousCommandeId);
            ps.setString(2, transporteur);
            ps.setString(3, numeroSuivi);
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                cles.next();
                id = cles.getLong(1);
            }
        }
        return lire(conn, "SELECT " + COLONNES + " FROM expedition e WHERE e.id = ?", id, null).get(0);
    }

    @Override
    public Optional<Expedition> trouverParSousCommande(Connection conn, long sousCommandeId) throws SQLException {
        List<Expedition> l = lire(conn, "SELECT " + COLONNES + " FROM expedition e WHERE e.sous_commande_id = ?",
                sousCommandeId, null);
        return l.isEmpty() ? Optional.empty() : Optional.of(l.get(0));
    }

    @Override
    public Optional<Expedition> trouverParNumeroSuivi(Connection conn, String numeroSuivi) throws SQLException {
        List<Expedition> l = lire(conn, "SELECT " + COLONNES + " FROM expedition e WHERE e.numero_suivi = ?",
                null, numeroSuivi);
        return l.isEmpty() ? Optional.empty() : Optional.of(l.get(0));
    }

    @Override
    public EvenementSuivi ajouterEvenement(Connection conn, long expeditionId, StatutSuivi statut,
                                           String description) throws SQLException {
        String sql = "INSERT INTO evenement_suivi (expedition_id, statut, description) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, expeditionId);
            ps.setString(2, statut.name());
            ps.setString(3, description);
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                cles.next();
                return new EvenementSuivi(cles.getLong(1), expeditionId, statut, description,
                        java.time.LocalDateTime.now());
            }
        }
    }

    @Override
    public List<EvenementSuivi> evenements(Connection conn, long expeditionId) throws SQLException {
        String sql = "SELECT id, expedition_id, statut, description, date_evenement FROM evenement_suivi "
                + "WHERE expedition_id = ? ORDER BY date_evenement, id";
        List<EvenementSuivi> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, expeditionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(mapperEvenement(rs));
                }
            }
        }
        return resultat;
    }

    @Override
    public Optional<EvenementSuivi> dernierEvenement(Connection conn, long expeditionId) throws SQLException {
        String sql = "SELECT id, expedition_id, statut, description, date_evenement FROM evenement_suivi "
                + "WHERE expedition_id = ? ORDER BY id DESC LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, expeditionId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapperEvenement(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<Expedition> enCours(Connection conn, int limite) throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM expedition e JOIN sous_commande sc ON sc.id = e.sous_commande_id "
                + "WHERE sc.statut = 'EXPEDIEE' ORDER BY e.id LIMIT ?";
        List<Expedition> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limite);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(mapper(rs));
                }
            }
        }
        return resultat;
    }

    private List<Expedition> lire(Connection conn, String sql, Long id, String texte) throws SQLException {
        List<Expedition> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (id != null) {
                ps.setLong(1, id);
            } else {
                ps.setString(1, texte);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(mapper(rs));
                }
            }
        }
        return resultat;
    }

    private Expedition mapper(ResultSet rs) throws SQLException {
        return new Expedition(rs.getLong("id"), rs.getLong("sous_commande_id"), rs.getString("transporteur"),
                rs.getString("numero_suivi"), rs.getTimestamp("date_expedition").toLocalDateTime());
    }

    private EvenementSuivi mapperEvenement(ResultSet rs) throws SQLException {
        return new EvenementSuivi(rs.getLong("id"), rs.getLong("expedition_id"),
                StatutSuivi.valueOf(rs.getString("statut")), rs.getString("description"),
                rs.getTimestamp("date_evenement").toLocalDateTime());
    }
}
