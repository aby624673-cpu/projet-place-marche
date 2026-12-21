package com.placemarche.dao;

import com.placemarche.modele.EtatOffre;
import com.placemarche.modele.Offre;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface OffreDao {

    Offre creer(Connection conn, Offre offre) throws SQLException;

    Optional<Offre> trouverParId(Connection conn, long id) throws SQLException;

    List<Offre> trouverParBoutique(Connection conn, long boutiqueId, int limite, int decalage)
            throws SQLException;

    // Offres actives d'un produit, du prix le plus bas au plus haut
    List<Offre> trouverActivesParProduit(Connection conn, long produitId) throws SQLException;

    // RG-02 : une seule offre par boutique, produit et état
    boolean existe(Connection conn, long boutiqueId, long produitId, EtatOffre etat) throws SQLException;

    void changerActif(Connection conn, long id, boolean actif) throws SQLException;

    void modifierPrix(Connection conn, long id, BigDecimal prix) throws SQLException;
        // Verrouille la ligne jusqu'à la fin de la transaction (SELECT ... FOR UPDATE)
    Optional<Offre> trouverParIdPourMiseAJour(Connection conn, long id) throws SQLException;

    // Les cinq méthodes suivantes renvoient false si la condition n'est pas respectée (RG-03)
    boolean ajusterStockPhysique(Connection conn, long id, int variation) throws SQLException;

    boolean reserver(Connection conn, long id, int quantite) throws SQLException;

    boolean liberer(Connection conn, long id, int quantite) throws SQLException;

    boolean sortirDuStock(Connection conn, long id, int quantite) throws SQLException;

    // EF-15 : offres actives dont le stock disponible est sous le seuil d'alerte
    List<Offre> trouverSousSeuil(Connection conn, long boutiqueId) throws SQLException;
    // Prix + seuil d'alerte + date d'expiration (null = pas de date)
    void modifierDetails(Connection conn, long id, BigDecimal prix, int seuilAlerte, java.time.LocalDate dateExpiration)
            throws SQLException;
    // Désactive les offres actives de la boutique dont la date d'expiration est atteinte ; renvoie leur nombre
    int desactiverExpirees(Connection conn, long boutiqueId) throws SQLException;
}
