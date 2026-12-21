package com.placemarche.dao;

import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.Optional;

public class UtilisateurDaoJdbc implements UtilisateurDao {

    private static final String COLONNES =
            "id, nom, email, mot_de_passe_hash, sel, telephone, role, date_creation";

    @Override
    public Utilisateur creer(Connection conn, Utilisateur u) throws SQLException {
        String sql = "INSERT INTO utilisateur (nom, email, mot_de_passe_hash, sel, telephone, role) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, u.getNom());
            ps.setString(2, u.getEmail());
            ps.setString(3, u.getMotDePasseHash());
            ps.setString(4, u.getSel());
            ps.setString(5, u.getTelephone());
            ps.setString(6, u.getRole().name());
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                if (cles.next()) {
                    u.setId(cles.getLong(1));
                }
            }
        }
        // On relit la ligne pour récupérer la date_creation fixée par MySQL
        return trouverParId(conn, u.getId()).orElse(u);
    }

    @Override
    public Optional<Utilisateur> trouverParId(Connection conn, long id) throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM utilisateur WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapper(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public Optional<Utilisateur> trouverParEmail(Connection conn, String email) throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM utilisateur WHERE email = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapper(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public boolean existeParEmail(Connection conn, String email) throws SQLException {
        String sql = "SELECT 1 FROM utilisateur WHERE email = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    @Override
    public void changerRole(Connection conn, long id, Role role) throws SQLException {
        String sql = "UPDATE utilisateur SET role = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, role.name());
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    // ResultSet -> objet, écrit à la main (exigé par l'énoncé)
    private Utilisateur mapper(ResultSet rs) throws SQLException {
        Utilisateur u = new Utilisateur();
        u.setId(rs.getLong("id"));
        u.setNom(rs.getString("nom"));
        u.setEmail(rs.getString("email"));
        u.setMotDePasseHash(rs.getString("mot_de_passe_hash"));
        u.setSel(rs.getString("sel"));
        u.setTelephone(rs.getString("telephone"));
        u.setRole(Role.valueOf(rs.getString("role")));
        Timestamp creation = rs.getTimestamp("date_creation");
        if (creation != null) {
            u.setDateCreation(creation.toLocalDateTime());
        }
        return u;
    }

    @Override
    public void changerMotDePasse(Connection conn, long id, String hash, String sel) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE utilisateur SET mot_de_passe_hash = ?, sel = ? WHERE id = ?")) {
            ps.setString(1, hash);
            ps.setString(2, sel);
            ps.setLong(3, id);
            ps.executeUpdate();
        }
    }

    @Override
    public void changerEmail(Connection conn, long id, String email) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("UPDATE utilisateur SET email = ? WHERE id = ?")) {
            ps.setString(1, email);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    @Override
    public void modifierProfil(Connection conn, long id, String nom, String telephone) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE utilisateur SET nom = ?, telephone = ? WHERE id = ?")) {
            ps.setString(1, nom);
            ps.setString(2, telephone);
            ps.setLong(3, id);
            ps.executeUpdate();
        }
    }
}
