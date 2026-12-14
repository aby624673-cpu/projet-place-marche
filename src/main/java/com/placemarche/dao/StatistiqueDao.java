package com.placemarche.dao;

import com.placemarche.modele.LigneReleve;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

/** Agrégats pour les relevés vendeur et les tableaux de bord (EF-23, EF-31). */
public interface StatistiqueDao {
    // Lignes des sous-commandes payées (PAYEE à LIVREE) d'une boutique sur [debut, finExclue[
    List<LigneReleve> lignesReleve(Connection conn, long boutiqueId, LocalDateTime debut, LocalDateTime finExclue,
                                   int limite) throws SQLException;
    long compterSousCommandesATraiter(Connection conn, long boutiqueId) throws SQLException;
    BigDecimal chiffreAffaires(Connection conn, long boutiqueId, LocalDateTime depuis) throws SQLException;
    long compterBoutiquesEnAttente(Connection conn) throws SQLException;
    // depuis = null : depuis le début
    BigDecimal commissionsPercues(Connection conn, LocalDateTime depuis) throws SQLException;
}
