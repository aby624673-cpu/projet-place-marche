package com.placemarche.dao;

import com.placemarche.modele.Produit;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface ProduitDao {

    Produit creer(Connection conn, Produit produit) throws SQLException;

    Optional<Produit> trouverParId(Connection conn, long id) throws SQLException;

    // Pagination SQL (LIMIT / OFFSET)
    List<Produit> trouverParCategorie(Connection conn, long categorieId, int limite, int decalage)
            throws SQLException;
}
