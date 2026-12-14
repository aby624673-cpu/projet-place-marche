package com.placemarche.dao;

import com.placemarche.modele.Avis;
import com.placemarche.modele.ContexteAvis;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface AvisDao {
    Optional<ContexteAvis> contexteLigne(Connection conn, long ligneCommandeId) throws SQLException;
    boolean existePourLigne(Connection conn, long ligneCommandeId) throws SQLException;
    Avis creer(Connection conn, long ligneCommandeId, long utilisateurId, long offreId, int note,
               String commentaire) throws SQLException;
    // Avis de toutes les offres d'un produit, les plus récents d'abord (pagination SQL)
    List<Avis> parProduit(Connection conn, long produitId, int limite, int decalage) throws SQLException;
    // Lignes de commande du client déjà notées
    Set<Long> ligneIdsAvisees(Connection conn, long clientId) throws SQLException;
}
