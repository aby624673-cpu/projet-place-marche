package com.placemarche.dao;

import com.placemarche.modele.MouvementStock;
import com.placemarche.modele.TypeMouvement;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class MouvementStockDaoJdbc implements MouvementStockDao {

    @Override
    public MouvementStock creer(Connection conn, MouvementStock m) throws SQLException {
        String sql = "INSERT INTO mouvement_stock (offre_id, utilisateur_id, type, quantite, commentaire) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, m.getOffreId());
            if (m.getUtilisateurId() == null) {
                ps.setNull(2, Types.BIGINT);          // mouvement fait par le système
            } else {
                ps.setLong(2, m.getUtilisateurId());
            }
            ps.setString(3, m.getType().name());
            ps.setInt(4, m.getQuantite());
            ps.setString(5, m.getCommentaire());
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                if (cles.next()) {
                    m.setId(cles.getLong(1));
                }
            }
        }
        return m;
    }

    @Override
    public List<MouvementStock> trouverParOffre(Connection conn, long offreId, int limite, int decalage)
            throws SQLException {
        String sql = "SELECT id, offre_id, utilisateur_id, type, quantite, commentaire, date_mouvement "
                + "FROM mouvement_stock WHERE offre_id = ? "
                + "ORDER BY date_mouvement DESC, id DESC LIMIT ? OFFSET ?";
        List<MouvementStock> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, offreId);
            ps.setInt(2, limite);
            ps.setInt(3, decalage);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MouvementStock m = new MouvementStock();
                    m.setId(rs.getLong("id"));
                    m.setOffreId(rs.getLong("offre_id"));
                    long utilisateur = rs.getLong("utilisateur_id");
                    m.setUtilisateurId(rs.wasNull() ? null : utilisateur);
                    m.setType(TypeMouvement.valueOf(rs.getString("type")));
                    m.setQuantite(rs.getInt("quantite"));
                    m.setCommentaire(rs.getString("commentaire"));
                    Timestamp date = rs.getTimestamp("date_mouvement");
                    if (date != null) {
                        m.setDate(date.toLocalDateTime());
                    }
                    resultat.add(m);
                }
            }
        }
        return resultat;
    }
}