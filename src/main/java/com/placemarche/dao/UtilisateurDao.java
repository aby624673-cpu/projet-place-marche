package com.placemarche.dao;

import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

public interface UtilisateurDao {

    // Insère l'utilisateur et renvoie l'objet complété (id, dateCreation)
    Utilisateur creer(Connection conn, Utilisateur utilisateur) throws SQLException;

    Optional<Utilisateur> trouverParId(Connection conn, long id) throws SQLException;

    Optional<Utilisateur> trouverParEmail(Connection conn, String email) throws SQLException;

    boolean existeParEmail(Connection conn, String email) throws SQLException;

    void changerRole(Connection conn, long id, Role role) throws SQLException;
    void changerMotDePasse(Connection conn, long id, String hash, String sel) throws SQLException;
    void changerEmail(Connection conn, long id, String email) throws SQLException;
    void modifierProfil(Connection conn, long id, String nom, String telephone) throws SQLException;
}
