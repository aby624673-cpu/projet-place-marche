package com.placemarche.dao;

import com.placemarche.modele.Adresse;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface AdresseDao {

    Adresse creer(Connection conn, Adresse adresse) throws SQLException;

    Optional<Adresse> trouverParId(Connection conn, long id) throws SQLException;

    List<Adresse> trouverParUtilisateur(Connection conn, long utilisateurId) throws SQLException;

    void retirerParDefaut(Connection conn, long utilisateurId) throws SQLException;

    void definirParDefaut(Connection conn, long id) throws SQLException;

    void supprimer(Connection conn, long id) throws SQLException;
}
