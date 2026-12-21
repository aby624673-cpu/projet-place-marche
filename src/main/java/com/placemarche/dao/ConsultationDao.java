package com.placemarche.dao;

import com.placemarche.modele.LigneVue;
import com.placemarche.modele.OffreProduit;
import com.placemarche.modele.SousCommandeVue;
import com.placemarche.modele.StatutSousCommande;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Requêtes de lecture avec jointures (libellés pour l'affichage et l'impression) : pas de N+1. */
public interface ConsultationDao {
    List<LigneVue> lignesDeCommande(Connection conn, long commandeId) throws SQLException;
    List<LigneVue> lignesDeSousCommande(Connection conn, long sousCommandeId) throws SQLException;
    Optional<SousCommandeVue> sousCommande(Connection conn, long sousCommandeId) throws SQLException;
    // statut = null : toutes les sous-commandes de la boutique
    List<SousCommandeVue> sousCommandesDeBoutique(Connection conn, long boutiqueId, StatutSousCommande statut,
                                                  int limite, int decalage) throws SQLException;
    List<SousCommandeVue> sousCommandesDeCommande(Connection conn, long commandeId) throws SQLException;
    // Offres d'une boutique avec le nom du produit (une seule requête avec jointure)
    List<OffreProduit> offresDeBoutique(Connection conn, long boutiqueId, int limite, int decalage)
            throws SQLException;
    // Offres ACTIVES de la boutique dont la date d'expiration est antérieure ou égale à jusquAu, les plus proches d'abord
    List<OffreProduit> offresExpirant(Connection conn, long boutiqueId, java.time.LocalDate jusquAu)
            throws SQLException;
}
