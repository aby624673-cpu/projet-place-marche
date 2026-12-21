package com.placemarche.dao;

import com.placemarche.modele.DemandeReinitialisation;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Optional;

public class ReinitialisationDaoJdbc implements ReinitialisationDao {

    @Override
    public void creer(Connection conn, long utilisateurId, String codeHash, String sel, LocalDateTime expireLe)
            throws SQLException {
        String sql = "INSERT INTO reinitialisation_mdp (utilisateur_id, code_hash, sel, expire_le) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, utilisateurId);
            ps.setString(2, codeHash);
            ps.setString(3, sel);
            ps.setTimestamp(4, Timestamp.valueOf(expireLe));
            ps.executeUpdate();
        }
    }

    @Override
    public void invaliderAnciennes(Connection conn, long utilisateurId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE reinitialisation_mdp SET utilise = TRUE WHERE utilisateur_id = ? AND utilise = FALSE")) {
            ps.setLong(1, utilisateurId);
            ps.executeUpdate();
        }
    }

    @Override
    public Optional<DemandeReinitialisation> derniereActive(Connection conn, long utilisateurId) throws SQLException {
        String sql = "SELECT id, utilisateur_id, code_hash, sel, expire_le, tentatives FROM reinitialisation_mdp "
                + "WHERE utilisateur_id = ? AND utilise = FALSE ORDER BY id DESC LIMIT 1 FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, utilisateurId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new DemandeReinitialisation(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                        rs.getTimestamp(5).toLocalDateTime(), rs.getInt(6)));
            }
        }
    }

    @Override
    public void incrementerTentatives(Connection conn, long id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE reinitialisation_mdp SET tentatives = tentatives + 1 WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    @Override
    public void marquerUtilisee(Connection conn, long id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("UPDATE reinitialisation_mdp SET utilise = TRUE WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }
}
