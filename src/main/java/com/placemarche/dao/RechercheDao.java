package com.placemarche.dao;

import com.placemarche.modele.CritereRecherche;
import com.placemarche.modele.OffreVue;
import com.placemarche.modele.ProduitResume;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

public interface RechercheDao {
    List<ProduitResume> rechercher(Connection conn, CritereRecherche critere) throws SQLException;
    long compter(Connection conn, CritereRecherche critere) throws SQLException;
    // Pour chaque facette (Marque, Vendeur, attributs), les valeurs possibles et leur nombre de produits
    Map<String, Map<String, Long>> facettes(Connection conn, CritereRecherche critere) throws SQLException;
    // Offres actives de boutiques validées, une seule requête avec jointure (pas de N+1)
    List<OffreVue> offresDuProduit(Connection conn, long produitId) throws SQLException;
    // { note moyenne, nombre d'avis } d'un produit
    double[] statistiquesAvis(Connection conn, long produitId) throws SQLException;
}
