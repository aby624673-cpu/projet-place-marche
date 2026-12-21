package com.placemarche.dao;

import com.placemarche.modele.AttributProduit;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public interface AttributProduitDao {

    AttributProduit creer(Connection conn, AttributProduit attribut) throws SQLException;

    List<AttributProduit> trouverParProduit(Connection conn, long produitId) throws SQLException;
    void supprimerParProduit(Connection conn, long produitId) throws SQLException;
}
