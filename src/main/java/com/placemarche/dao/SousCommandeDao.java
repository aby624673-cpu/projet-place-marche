package com.placemarche.dao;

import com.placemarche.modele.SousCommande;
import com.placemarche.modele.StatutSousCommande;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface SousCommandeDao {

    SousCommande creer(Connection conn, SousCommande sousCommande) throws SQLException;

    List<SousCommande> trouverParCommande(Connection conn, long commandeId) throws SQLException;

    List<SousCommande> trouverParBoutique(Connection conn, long boutiqueId, int limite, int decalage)
            throws SQLException;

    void changerStatutParCommande(Connection conn, long commandeId, StatutSousCommande statut)
            throws SQLException;
    Optional<SousCommande> trouverParId(Connection conn, long id) throws SQLException;
    // Verrouille la sous-commande jusqu'à la fin de la transaction (SELECT ... FOR UPDATE)
    Optional<SousCommande> trouverParIdPourMiseAJour(Connection conn, long id) throws SQLException;
    void changerStatut(Connection conn, long id, StatutSousCommande statut) throws SQLException;
}
