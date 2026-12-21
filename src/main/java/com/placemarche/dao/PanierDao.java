package com.placemarche.dao;

import com.placemarche.modele.LignePanier;
import com.placemarche.modele.Panier;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface PanierDao {

    Optional<Panier> trouverParUtilisateur(Connection conn, long utilisateurId) throws SQLException;

    Panier creer(Connection conn, long utilisateurId) throws SQLException;

    // Les lignes d'un panier, chacune avec son offre (une seule requête avec jointure)
    List<LignePanier> trouverLignes(Connection conn, long panierId) throws SQLException;

    void ajouterLigne(Connection conn, long panierId, long offreId, int quantite) throws SQLException;

    void modifierQuantite(Connection conn, long panierId, long offreId, int quantite) throws SQLException;

    // Renvoie false si l'article n'était pas dans le panier
    boolean supprimerLigne(Connection conn, long panierId, long offreId) throws SQLException;

    void vider(Connection conn, long panierId) throws SQLException;

    // Met à jour la date de dernière modification du panier
    void toucher(Connection conn, long panierId) throws SQLException;
}
