package com.placemarche.dao;

import com.placemarche.modele.Paiement;
import com.placemarche.modele.StatutPaiement;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface PaiementDao {
    // Insère un paiement au statut INITIE ; id_transaction est unique (RG-10)
    Paiement creer(Connection conn, long commandeId, String idTransaction, BigDecimal montant) throws SQLException;
    Optional<Paiement> trouverParTransactionPourMiseAJour(Connection conn, String idTransaction) throws SQLException;
    Optional<Paiement> trouverReussiParCommandePourMiseAJour(Connection conn, long commandeId) throws SQLException;
    List<Paiement> trouverParCommande(Connection conn, long commandeId) throws SQLException;
    void changerStatut(Connection conn, long id, StatutPaiement statut) throws SQLException;
}
