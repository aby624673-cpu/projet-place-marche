package com.placemarche.dao;

import com.placemarche.modele.EvenementSuivi;
import com.placemarche.modele.Expedition;
import com.placemarche.modele.StatutSuivi;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface ExpeditionDao {
    Expedition creer(Connection conn, long sousCommandeId, String transporteur, String numeroSuivi)
            throws SQLException;
    Optional<Expedition> trouverParSousCommande(Connection conn, long sousCommandeId) throws SQLException;
    Optional<Expedition> trouverParNumeroSuivi(Connection conn, String numeroSuivi) throws SQLException;
    EvenementSuivi ajouterEvenement(Connection conn, long expeditionId, StatutSuivi statut, String description)
            throws SQLException;
    // Du plus ancien au plus récent
    List<EvenementSuivi> evenements(Connection conn, long expeditionId) throws SQLException;
    Optional<EvenementSuivi> dernierEvenement(Connection conn, long expeditionId) throws SQLException;
    // Expéditions dont la sous-commande est EXPEDIEE (suivi en cours)
    List<Expedition> enCours(Connection conn, int limite) throws SQLException;
}
