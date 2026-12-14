package com.placemarche.dao;

import com.placemarche.modele.Categorie;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface CategorieDao {

    Categorie creer(Connection conn, Categorie categorie) throws SQLException;

    Optional<Categorie> trouverParId(Connection conn, long id) throws SQLException;

    List<Categorie> trouverToutes(Connection conn) throws SQLException;

    // parentId = null : les catégories racines
    List<Categorie> trouverEnfants(Connection conn, Long parentId) throws SQLException;

    void modifier(Connection conn, Categorie categorie) throws SQLException;

    void supprimer(Connection conn, long id) throws SQLException;
}
