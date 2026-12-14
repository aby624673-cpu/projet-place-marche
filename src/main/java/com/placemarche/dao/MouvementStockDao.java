package com.placemarche.dao;

import com.placemarche.modele.MouvementStock;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public interface MouvementStockDao {

    MouvementStock creer(Connection conn, MouvementStock mouvement) throws SQLException;

    // Les plus récents d'abord, avec pagination SQL
    List<MouvementStock> trouverParOffre(Connection conn, long offreId, int limite, int decalage)
            throws SQLException;
}