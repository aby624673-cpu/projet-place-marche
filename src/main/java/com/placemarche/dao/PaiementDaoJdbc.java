package com.placemarche.dao;

import com.placemarche.modele.Paiement;
import com.placemarche.modele.StatutPaiement;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PaiementDaoJdbc implements PaiementDao {

    private static final String COLONNES = "id, commande_id, id_transaction, montant, statut, date_paiement, "
            + "date_remboursement";

    @Override
    public Paiement creer(Connection conn, long commandeId, String idTransaction, BigDecimal montant)
            throws SQLException {
        String sql = "INSERT INTO paiement (commande_id, id_transaction, montant, statut) VALUES (?, ?, ?, 'INITIE')";
        long id;
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, commandeId);
            ps.setString(2, idTransaction);
            ps.setBigDecimal(3, montant);
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                cles.next();
                id = cles.getLong(1);
            }
        }
        return lire(conn, "SELECT " + COLONNES + " FROM paiement WHERE id = ?", id).get(0);
    }

    @Override
    public Optional<Paiement> trouverParTransactionPourMiseAJour(Connection conn, String idTransaction)
            throws SQLException {
        List<Paiement> liste = lire(conn, "SELECT " + COLONNES
                + " FROM paiement WHERE id_transaction = ? FOR UPDATE", idTransaction);
        return liste.isEmpty() ? Optional.empty() : Optional.of(liste.get(0));
    }

    @Override
    public Optional<Paiement> trouverReussiParCommandePourMiseAJour(Connection conn, long commandeId)
            throws SQLException {
        List<Paiement> liste = lire(conn, "SELECT " + COLONNES
                + " FROM paiement WHERE commande_id = ? AND statut = 'REUSSI' FOR UPDATE", commandeId);
        return liste.isEmpty() ? Optional.empty() : Optional.of(liste.get(0));
    }

    @Override
    public List<Paiement> trouverParCommande(Connection conn, long commandeId) throws SQLException {
        return lire(conn, "SELECT " + COLONNES + " FROM paiement WHERE commande_id = ? ORDER BY id", commandeId);
    }

    @Override
    public void changerStatut(Connection conn, long id, StatutPaiement statut) throws SQLException {
        String sql = statut == StatutPaiement.REMBOURSE
                ? "UPDATE paiement SET statut = ?, date_remboursement = CURRENT_TIMESTAMP WHERE id = ?"
                : "UPDATE paiement SET statut = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, statut.name());
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    private List<Paiement> lire(Connection conn, String sql, Object parametre) throws SQLException {
        List<Paiement> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (parametre instanceof Long l) {
                ps.setLong(1, l);
            } else {
                ps.setString(1, (String) parametre);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp remboursement = rs.getTimestamp("date_remboursement");
                    resultat.add(new Paiement(rs.getLong("id"), rs.getLong("commande_id"),
                            rs.getString("id_transaction"), rs.getBigDecimal("montant"),
                            StatutPaiement.valueOf(rs.getString("statut")),
                            rs.getTimestamp("date_paiement").toLocalDateTime(),
                            remboursement == null ? null : remboursement.toLocalDateTime()));
                }
            }
        }
        return resultat;
    }
}
