package com.placemarche.dao;

import com.placemarche.modele.Commande;
import com.placemarche.modele.StatutCommande;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CommandeDaoJdbc implements CommandeDao {

    private static final String COLONNES = "id, numero, client_id, adresse_livraison_id, statut, total, "
            + "date_creation, date_expiration";

    @Override
    public Commande creer(Connection conn, Commande c) throws SQLException {
        String sql = "INSERT INTO commande (numero, client_id, adresse_livraison_id, statut, total, "
                + "date_creation, date_expiration) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, c.getNumero());
            ps.setLong(2, c.getClientId());
            ps.setLong(3, c.getAdresseLivraisonId());
            ps.setString(4, c.getStatut().name());
            ps.setBigDecimal(5, c.getTotal());
            ps.setTimestamp(6, Timestamp.valueOf(c.getDateCreation()));
            ps.setTimestamp(7, Timestamp.valueOf(c.getDateExpiration()));
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                if (cles.next()) {
                    c.setId(cles.getLong(1));
                }
            }
        }
        return c;
    }

    @Override
    public Optional<Commande> trouverParId(Connection conn, long id) throws SQLException {
        return lire(conn, "SELECT " + COLONNES + " FROM commande WHERE id = ?", id);
    }

    @Override
    public Optional<Commande> trouverParIdPourMiseAJour(Connection conn, long id) throws SQLException {
        return lire(conn, "SELECT " + COLONNES + " FROM commande WHERE id = ? FOR UPDATE", id);
    }

    @Override
    public List<Commande> trouverParClient(Connection conn, long clientId, int limite, int decalage)
            throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM commande WHERE client_id = ? "
                + "ORDER BY date_creation DESC, id DESC LIMIT ? OFFSET ?";
        List<Commande> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, clientId);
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
    public List<Long> trouverIdsExpires(Connection conn, LocalDateTime maintenant, int limite)
            throws SQLException {
        String sql = "SELECT id FROM commande WHERE statut = 'EN_ATTENTE' AND date_expiration < ? "
                + "ORDER BY date_expiration LIMIT ?";
        List<Long> ids = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(maintenant));
            ps.setInt(2, limite);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong(1));
                }
            }
        }
        return ids;
    }

    @Override
    public void changerStatut(Connection conn, long id, StatutCommande statut) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("UPDATE commande SET statut = ? WHERE id = ?")) {
            ps.setString(1, statut.name());
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    private Optional<Commande> lire(Connection conn, String sql, long id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapper(rs)) : Optional.empty();
            }
        }
    }

    private Commande mapper(ResultSet rs) throws SQLException {
        Commande c = new Commande();
        c.setId(rs.getLong("id"));
        c.setNumero(rs.getString("numero"));
        c.setClientId(rs.getLong("client_id"));
        c.setAdresseLivraisonId(rs.getLong("adresse_livraison_id"));
        c.setStatut(StatutCommande.valueOf(rs.getString("statut")));
        c.setTotal(rs.getBigDecimal("total"));
        c.setDateCreation(rs.getTimestamp("date_creation").toLocalDateTime());
        c.setDateExpiration(rs.getTimestamp("date_expiration").toLocalDateTime());
        return c;
    }
}
