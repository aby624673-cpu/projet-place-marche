package com.placemarche.dao;

import com.placemarche.modele.LigneCommande;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public interface LigneCommandeDao {

    LigneCommande creer(Connection conn, LigneCommande ligne) throws SQLException;

    // Toutes les lignes de plusieurs sous-commandes en une seule requête (pas de N+1)
    List<LigneCommande> trouverParSousCommandes(Connection conn, List<Long> sousCommandeIds)
            throws SQLException;
}