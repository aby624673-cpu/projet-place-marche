package com.placemarche.service;

import com.placemarche.dao.BoutiqueDao;
import com.placemarche.dao.MouvementStockDao;
import com.placemarche.dao.OffreDao;
import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.MouvementStock;
import com.placemarche.modele.Offre;
import com.placemarche.modele.Role;
import com.placemarche.modele.StockInsuffisantException;
import com.placemarche.modele.TypeMouvement;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;
import com.placemarche.util.Journal;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public class StockService {

    private static final int STOCK_MAX = 1_000_000;

    private final OffreDao offreDao;
    private final BoutiqueDao boutiqueDao;
    private final MouvementStockDao mouvementDao;

    public StockService(OffreDao offreDao, BoutiqueDao boutiqueDao, MouvementStockDao mouvementDao) {
        this.offreDao = offreDao;
        this.boutiqueDao = boutiqueDao;
        this.mouvementDao = mouvementDao;
    }

    // ==================== Opérations du vendeur (EF-13) ====================

    public Offre entree(Utilisateur acteur, long offreId, int quantite, String commentaire) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        int q = validerQuantite(quantite);
        String note = Validation.texteFacultatif(commentaire, "commentaire", 255);
        return Transactions.executer(conn -> {
            Offre offre = offrePropre(conn, acteur, offreId);
            if ((long) offre.getStockPhysique() + q > STOCK_MAX) {
                throw new ValidationException("quantité",
                        "Le stock ne peut pas dépasser " + STOCK_MAX + " unités.");
            }
            offreDao.ajusterStockPhysique(conn, offreId, q);
            journaliser(conn, offreId, acteur.getId(), TypeMouvement.ENTREE, q, note);
            return relire(conn, offreId);
        });
    }

    public Offre sortie(Utilisateur acteur, long offreId, int quantite, String commentaire) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        int q = validerQuantite(quantite);
        String note = Validation.texteFacultatif(commentaire, "commentaire", 255);
        return Transactions.executer(conn -> {
            Offre offre = offrePropre(conn, acteur, offreId);
            // RG-03 : on ne peut pas sortir plus que le stock physique non réservé
            if (!offreDao.ajusterStockPhysique(conn, offreId, -q)) {
                throw new StockInsuffisantException("Sortie impossible : seulement "
                        + offre.stockDisponible() + " unité(s) disponible(s).");
            }
            journaliser(conn, offreId, acteur.getId(), TypeMouvement.SORTIE, q, note);
            return controlerSeuil(conn, offreId);
        });
    }

    // Inventaire : fixe le stock physique à une valeur ; le mouvement garde l'écart (positif ou négatif)
    public Offre ajusterA(Utilisateur acteur, long offreId, int nouveauStock, String commentaire) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        if (nouveauStock < 0 || nouveauStock > STOCK_MAX) {
            throw new ValidationException("stock", "Le stock doit être compris entre 0 et " + STOCK_MAX + ".");
        }
        String note = Validation.texteFacultatif(commentaire, "commentaire", 255);
        return Transactions.executer(conn -> {
            Offre offre = offrePropre(conn, acteur, offreId);
            int ecart = nouveauStock - offre.getStockPhysique();
            if (ecart == 0) {
                throw new ValidationException("stock", "Le stock est déjà égal à cette valeur.");
            }
            if (!offreDao.ajusterStockPhysique(conn, offreId, ecart)) {
                throw new ValidationException("stock",
                        "Le stock ne peut pas être inférieur au stock réservé (" + offre.getStockReserve() + ").");
            }
            journaliser(conn, offreId, acteur.getId(), TypeMouvement.AJUSTEMENT, ecart, note);
            return controlerSeuil(conn, offreId);
        });
    }

    // EF-13 : historique des mouvements, les plus récents d'abord
    public List<MouvementStock> historique(Utilisateur acteur, long offreId, int page, int taille) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        int limite = Validation.taillePage(taille);
        int decalage = Validation.decalage(page, taille);
        return Transactions.executer(conn -> {
            offrePropre(conn, acteur, offreId);
            return mouvementDao.trouverParOffre(conn, offreId, limite, decalage);
        });
    }

    // EF-15 : tableau de bord du vendeur
    public List<Offre> offresSousSeuil(Utilisateur acteur, long boutiqueId) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        return Transactions.executer(conn -> {
            Boutique boutique = boutiqueDao.trouverParId(conn, boutiqueId)
                    .orElseThrow(() -> new ValidationException("Boutique introuvable."));
            if (boutique.getProprietaireId() != acteur.getId()) {
                throw new AccesRefuseException("Cette boutique ne vous appartient pas.");
            }
            return offreDao.trouverSousSeuil(conn, boutiqueId);
        });
    }

    // ============ Opérations internes (appelées dans la transaction d'une commande) ============

    // EF-14 : à la création de la commande, le stock est réservé
    public void reserver(Connection conn, long offreId, int quantite, Long utilisateurId, String commentaire)
            throws SQLException {
        int q = validerQuantite(quantite);
        if (!offreDao.reserver(conn, offreId, q)) {
            Offre offre = offreDao.trouverParIdPourMiseAJour(conn, offreId)                    .orElseThrow(() -> new ValidationException("Offre introuvable."));
            if (!offre.isActif()) {
                throw new ValidationException("Cette offre n'est plus disponible à la vente.");
            }
            if (offre.isExpiree()) {
                throw new ValidationException("Ce produit a atteint sa date d'expiration : il n'est plus en vente.");
            }
            throw new StockInsuffisantException("Stock insuffisant : " + offre.stockDisponible()
                    + " unité(s) disponible(s), " + q + " demandée(s).");
        }
        journaliser(conn, offreId, utilisateurId, TypeMouvement.RESERVATION, q, commentaire);
        controlerSeuil(conn, offreId);
    }

    // RG-06 et annulation : la réservation est libérée
    public void liberer(Connection conn, long offreId, int quantite, Long utilisateurId, String commentaire)
            throws SQLException {
        int q = validerQuantite(quantite);
        if (!offreDao.liberer(conn, offreId, q)) {
            throw new IllegalStateException("Libération impossible : la quantité dépasse le stock réservé.");
        }
        journaliser(conn, offreId, utilisateurId, TypeMouvement.LIBERATION, q, commentaire);
    }

    // EF-14 : au paiement, la réservation devient une sortie définitive
    public void sortir(Connection conn, long offreId, int quantite, Long utilisateurId, String commentaire)
            throws SQLException {
        int q = validerQuantite(quantite);
        if (!offreDao.sortirDuStock(conn, offreId, q)) {
            throw new IllegalStateException("Sortie impossible : la quantité dépasse le stock réservé.");
        }
        journaliser(conn, offreId, utilisateurId, TypeMouvement.SORTIE, q, commentaire);
        controlerSeuil(conn, offreId);
    }

    // RG-11 : annulation d'une commande payée, la marchandise non expédiée revient en stock
    public void reintegrer(Connection conn, long offreId, int quantite, Long utilisateurId, String commentaire)
            throws SQLException {
        int q = validerQuantite(quantite);
        offreDao.ajusterStockPhysique(conn, offreId, q);
        journaliser(conn, offreId, utilisateurId, TypeMouvement.ENTREE, q, commentaire);
    }

    // ==================== Outils privés ====================

    private int validerQuantite(int quantite) {
        if (quantite < 1 || quantite > STOCK_MAX) {
            throw new ValidationException("quantité", "La quantité doit être comprise entre 1 et " + STOCK_MAX + ".");
        }
        return quantite;
    }

    // RG-15 : l'offre appartient à une boutique de l'acteur. La ligne est verrouillée jusqu'au commit.
    private Offre offrePropre(Connection conn, Utilisateur acteur, long offreId) throws SQLException {
        Offre offre = offreDao.trouverParIdPourMiseAJour(conn, offreId)
                .orElseThrow(() -> new ValidationException("Offre introuvable."));
        Boutique boutique = boutiqueDao.trouverParId(conn, offre.getBoutiqueId())
                .orElseThrow(() -> new ValidationException("Boutique introuvable."));
        if (boutique.getProprietaireId() != acteur.getId()) {
            throw new AccesRefuseException("Cette offre ne vous appartient pas.");
        }
        return offre;
    }

    private void journaliser(Connection conn, long offreId, Long utilisateurId, TypeMouvement type,
                             int quantite, String commentaire) throws SQLException {
        mouvementDao.creer(conn, new MouvementStock(offreId, utilisateurId, type, quantite, commentaire));
    }

    private Offre relire(Connection conn, long offreId) throws SQLException {
        return offreDao.trouverParId(conn, offreId).orElseThrow();
    }

    // EF-15 : trace dans le journal quand le stock disponible passe sous le seuil
    private Offre controlerSeuil(Connection conn, long offreId) throws SQLException {
        Offre offre = relire(conn, offreId);
        if (offre.estSousSeuil()) {
            Journal.ecrire("ALERTE STOCK : offre n°" + offre.getId() + " - disponible "
                    + offre.stockDisponible() + ", seuil d'alerte " + offre.getSeuilAlerte());
        }
        return offre;
    }
}
