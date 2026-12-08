package com.placemarche.dao;

import com.placemarche.modele.Adresse;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class AdresseDaoJdbc implements AdresseDao {

    private static final String COLONNES =
            "id, utilisateur_id, libelle, rue, ville, region, pays, telephone, par_defaut";

    @Override
    public Adresse creer(Connection conn, Adresse a) throws SQLException {
        String sql = "INSERT INTO adresse (utilisateur_id, libelle, rue, ville, region, pays, "
                + "telephone, par_defaut) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, a.getUtilisateurId());
            ps.setString(2, a.getLibelle());
            ps.setString(3, a.getRue());
            ps.setString(4, a.getVille());
            ps.setString(5, a.getRegion());
            ps.setString(6, a.getPays());
            ps.setString(7, a.getTelephone());
            ps.setBoolean(8, a.isParDefaut());
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                if (cles.next()) {
                    a.setId(cles.getLong(1));
                }
            }
        }
        return a;
    }

    @Override
    public Optional<Adresse> trouverParId(Connection conn, long id) throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM adresse WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapper(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<Adresse> trouverParUtilisateur(Connection conn, long utilisateurId) throws SQLException {
        String sql = "SELECT " + COLONNES + " FROM adresse WHERE utilisateur_id = ? "
                + "ORDER BY par_defaut DESC, id";
        List<Adresse> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, utilisateurId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(mapper(rs));
                }
            }
        }
        return resultat;
    }

    @Override
    public void retirerParDefaut(Connection conn, long utilisateurId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE adresse SET par_defaut = FALSE WHERE utilisateur_id = ?")) {
            ps.setLong(1, utilisateurId);
            ps.executeUpdate();
        }
    }

    @Override
    public void definirParDefaut(Connection conn, long id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE adresse SET par_defaut = TRUE WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    @Override
    public void supprimer(Connection conn, long id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM adresse WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    private Adresse mapper(ResultSet rs) throws SQLException {
        Adresse a = new Adresse();
        a.setId(rs.getLong("id"));
        a.setUtilisateurId(rs.getLong("utilisateur_id"));
        a.setLibelle(rs.getString("libelle"));
        a.setRue(rs.getString("rue"));
        a.setVille(rs.getString("ville"));
        a.setRegion(rs.getString("region"));
        a.setPays(rs.getString("pays"));
        a.setTelephone(rs.getString("telephone"));
        a.setParDefaut(rs.getBoolean("par_defaut"));
        return a;
    }
}
