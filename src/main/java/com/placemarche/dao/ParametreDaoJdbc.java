package com.placemarche.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public class ParametreDaoJdbc implements ParametreDao {

    @Override
    public Optional<String> lire(Connection conn, String cle) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT valeur FROM parametre_plateforme WHERE cle = ?")) {
            ps.setString(1, cle);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getString(1)) : Optional.empty();
            }
        }
    }

    @Override
    public void ecrire(Connection conn, String cle, String valeur) throws SQLException {
        String sql = "INSERT INTO parametre_plateforme (cle, valeur) VALUES (?, ?) "
                + "ON DUPLICATE KEY UPDATE valeur = VALUES(valeur)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, cle);
            ps.setString(2, valeur);
            ps.executeUpdate();
        }
    }
}
