package com.placemarche.dao;

import com.placemarche.modele.Boutique;
import com.placemarche.modele.StatutBoutique;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface BoutiqueDao {

    Boutique creer(Connection conn, Boutique boutique) throws SQLException;

    Optional<Boutique> trouverParId(Connection conn, long id) throws SQLException;

    List<Boutique> trouverParProprietaire(Connection conn, long proprietaireId) throws SQLException;

    List<Boutique> trouverParStatut(Connection conn, StatutBoutique statut) throws SQLException;

    boolean existeParNom(Connection conn, String nom) throws SQLException;

    void changerStatut(Connection conn, long id, StatutBoutique statut) throws SQLException;

    // RG-01 : la suspension d'une boutique désactive toutes ses offres
    int desactiverOffres(Connection conn, long boutiqueId) throws SQLException;
    // Taux propre au vendeur (RG-08) ; null = pas de taux propre
    void changerTaux(Connection conn, long id, java.math.BigDecimal taux) throws SQLException;
}
