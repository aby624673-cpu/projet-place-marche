package com.placemarche.dao;

import com.placemarche.modele.Commande;
import com.placemarche.modele.StatutCommande;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CommandeDao {

    // Insère la ligne de la table commande (pas ses sous-commandes)
    Commande creer(Connection conn, Commande commande) throws SQLException;

    Optional<Commande> trouverParId(Connection conn, long id) throws SQLException;

    // Verrouille la commande jusqu'à la fin de la transaction
    Optional<Commande> trouverParIdPourMiseAJour(Connection conn, long id) throws SQLException;

    List<Commande> trouverParClient(Connection conn, long clientId, int limite, int decalage)
            throws SQLException;

    // RG-06 : commandes EN_ATTENTE dont la date d'expiration est dépassée
    List<Long> trouverIdsExpires(Connection conn, LocalDateTime maintenant, int limite) throws SQLException;

    void changerStatut(Connection conn, long id, StatutCommande statut) throws SQLException;
}