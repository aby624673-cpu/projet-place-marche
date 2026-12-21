package com.placemarche.dao;

import com.placemarche.modele.DemandeReinitialisation;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Optional;

public interface ReinitialisationDao {
    void creer(Connection conn, long utilisateurId, String codeHash, String sel, LocalDateTime expireLe)
            throws SQLException;
    // Les anciennes demandes d'un utilisateur ne sont plus utilisables dès qu'une nouvelle est faite
    void invaliderAnciennes(Connection conn, long utilisateurId) throws SQLException;
    // Dernière demande non utilisée, verrouillée (SELECT ... FOR UPDATE)
    Optional<DemandeReinitialisation> derniereActive(Connection conn, long utilisateurId) throws SQLException;
    void incrementerTentatives(Connection conn, long id) throws SQLException;
    void marquerUtilisee(Connection conn, long id) throws SQLException;
}
