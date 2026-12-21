package com.placemarche.service;

import com.placemarche.dao.BoutiqueDao;
import com.placemarche.dao.OffreDao;
import com.placemarche.dao.ProduitDao;
import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.EtatOffre;
import com.placemarche.modele.Offre;
import com.placemarche.modele.Role;
import com.placemarche.modele.StatutBoutique;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;
import com.placemarche.dao.MouvementStockDao;
import com.placemarche.dao.MouvementStockDaoJdbc;
import com.placemarche.modele.MouvementStock;
import com.placemarche.modele.TypeMouvement;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public class OffreService {

    private static final int ERREUR_DOUBLON_MYSQL = 1062;
    private static final BigDecimal PRIX_MAX = new BigDecimal("9999999999.99");   // DECIMAL(12,2)
    private static final int STOCK_MAX = 1_000_000;

       private final OffreDao offreDao;
    private final BoutiqueDao boutiqueDao;
    private final ProduitDao produitDao;
    private final MouvementStockDao mouvementDao;

    public OffreService(OffreDao offreDao, BoutiqueDao boutiqueDao, ProduitDao produitDao) {
        this(offreDao, boutiqueDao, produitDao, new MouvementStockDaoJdbc());
    }

    public OffreService(OffreDao offreDao, BoutiqueDao boutiqueDao, ProduitDao produitDao,
                        MouvementStockDao mouvementDao) {
        this.offreDao = offreDao;
        this.boutiqueDao = boutiqueDao;
        this.produitDao = produitDao;
        this.mouvementDao = mouvementDao;
    }

    // EF-07 : le vendeur publie son offre (prix, stock, état) pour un produit existant
    public Offre publier(Utilisateur acteur, long boutiqueId, long produitId, EtatOffre etat,
                         BigDecimal prix, int stockInitial, int seuilAlerte) {
        return publier(acteur, boutiqueId, produitId, etat, prix, stockInitial, seuilAlerte, null);
    }

    // Même chose avec une date d'expiration facultative (produit périssable)
    public Offre publier(Utilisateur acteur, long boutiqueId, long produitId, EtatOffre etat,
                         BigDecimal prix, int stockInitial, int seuilAlerte, LocalDate dateExpiration) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        LocalDate expiration = validerExpiration(dateExpiration);
        if (etat == null) {
            throw new ValidationException("état", "L'état de l'offre est obligatoire.");
        }
        BigDecimal prixValide = validerPrix(prix);
        int stock = validerEntier(stockInitial, "stock", 0, STOCK_MAX);
        int seuil = validerEntier(seuilAlerte, "seuil d'alerte", 0, STOCK_MAX);

        return Transactions.executer(conn -> {
            Boutique boutique = boutiquePropre(conn, acteur, boutiqueId);
            exigerBoutiqueValidee(boutique);                                  // RG-01
            produitDao.trouverParId(conn, produitId)
                    .orElseThrow(() -> new ValidationException("produit", "Le produit est introuvable."));
            if (offreDao.existe(conn, boutiqueId, produitId, etat)) {         // RG-02
                throw new ValidationException("état",
                        "Vous avez déjà une offre « " + etat + " » pour ce produit.");
            }
            try {
                Offre aCreer = new Offre(produitId, boutiqueId, etat, prixValide, stock, seuil);
                aCreer.setDateExpiration(expiration);
                Offre creee = offreDao.creer(conn, aCreer);
                if (stock > 0) {
                    mouvementDao.creer(conn, new MouvementStock(creee.getId(), acteur.getId(),
                            TypeMouvement.ENTREE, stock, "Stock initial"));
                }
                return creee;            } catch (SQLException e) {
                if (e.getErrorCode() == ERREUR_DOUBLON_MYSQL) {               // RG-02, même en concurrence
                    throw new ValidationException("état",
                            "Vous avez déjà une offre « " + etat + " » pour ce produit.");
                }
                throw e;
            }
        });
    }

    // Changer le prix n'affecte pas les commandes passées : leur prix est figé (RG-05)
    public Offre modifierPrix(Utilisateur acteur, long offreId, BigDecimal nouveauPrix) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        BigDecimal prixValide = validerPrix(nouveauPrix);
        return Transactions.executer(conn -> {
            offrePropre(conn, acteur, offreId);
            offreDao.modifierPrix(conn, offreId, prixValide);
            return offreDao.trouverParId(conn, offreId).orElseThrow();
        });
    }

    /** Modifie d'un coup le prix, le seuil d'alerte et la date d'expiration (null = pas de date). */
    public Offre modifierDetails(Utilisateur acteur, long offreId, BigDecimal nouveauPrix, int seuilAlerte,
                                 LocalDate dateExpiration) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        BigDecimal prixValide = validerPrix(nouveauPrix);
        int seuil = validerEntier(seuilAlerte, "seuil d'alerte", 0, STOCK_MAX);
        LocalDate expiration = validerExpiration(dateExpiration);
        return Transactions.executer(conn -> {
            offrePropre(conn, acteur, offreId);
            offreDao.modifierDetails(conn, offreId, prixValide, seuil, expiration);
            return offreDao.trouverParId(conn, offreId).orElseThrow();
        });
    }

    /** Retire de la vente toutes les offres expirées de la boutique. Renvoie leur nombre. */
    public int desactiverOffresExpirees(Utilisateur acteur, long boutiqueId) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        return Transactions.executer(conn -> {
            boutiquePropre(conn, acteur, boutiqueId);
            return offreDao.desactiverExpirees(conn, boutiqueId);
        });
    }

    // EF-08
    public Offre desactiver(Utilisateur acteur, long offreId) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        return Transactions.executer(conn -> {
            offrePropre(conn, acteur, offreId);
            offreDao.changerActif(conn, offreId, false);
            return offreDao.trouverParId(conn, offreId).orElseThrow();
        });
    }

    // EF-08 + RG-01 : une offre ne se réactive que si la boutique est validée
    public Offre activer(Utilisateur acteur, long offreId) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        return Transactions.executer(conn -> {
            OffreEtBoutique propre = offrePropre(conn, acteur, offreId);
            exigerBoutiqueValidee(propre.boutique());
            if (propre.offre().isExpiree()) {
                throw new ValidationException("date d'expiration", "Ce produit a atteint sa date d'expiration : "
                        + "modifiez la date (nouveau lot) avant de le remettre en vente.");
            }
            offreDao.changerActif(conn, offreId, true);
            return offreDao.trouverParId(conn, offreId).orElseThrow();
        });
    }

    // RG-15 : un vendeur ne voit que les offres de sa boutique
    public List<Offre> mesOffres(Utilisateur acteur, long boutiqueId, int page, int taille) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        int limite = Validation.taillePage(taille);
        int decalage = Validation.decalage(page, taille);
        return Transactions.executer(conn -> {
            boutiquePropre(conn, acteur, boutiqueId);
            return offreDao.trouverParBoutique(conn, boutiqueId, limite, decalage);
        });
    }

    // Lecture publique : offres actives d'un produit, du prix le plus bas au plus haut
    public List<Offre> offresDuProduit(long produitId) {
        return Transactions.executer(conn -> offreDao.trouverActivesParProduit(conn, produitId));
    }

    // ---------- contrôles ----------

    private BigDecimal validerPrix(BigDecimal prix) {
        if (prix == null) {
            throw new ValidationException("prix", "Le prix est obligatoire.");
        }
        if (prix.signum() <= 0) {
            throw new ValidationException("prix", "Le prix doit être supérieur à 0.");
        }
        if (prix.stripTrailingZeros().scale() > 2) {
            throw new ValidationException("prix", "Le prix accepte au maximum 2 décimales.");
        }
        if (prix.compareTo(PRIX_MAX) > 0) {
            throw new ValidationException("prix", "Le prix est trop élevé.");
        }
        return prix.setScale(2, RoundingMode.UNNECESSARY);
    }

    // La date d'expiration est facultative ; si elle est donnée, elle doit être future (et raisonnable)
    private LocalDate validerExpiration(LocalDate date) {
        if (date == null) {
            return null;
        }
        if (!date.isAfter(LocalDate.now())) {
            throw new ValidationException("date d'expiration", "La date d'expiration doit être postérieure à aujourd'hui.");
        }
        if (date.isAfter(LocalDate.now().plusYears(15))) {
            throw new ValidationException("date d'expiration", "La date d'expiration est trop éloignée.");
        }
        return date;
    }

    private int validerEntier(int valeur, String champ, int min, int max) {
        if (valeur < min || valeur > max) {
            throw new ValidationException(champ,
                    "Le champ « " + champ + " » doit être compris entre " + min + " et " + max + ".");
        }
        return valeur;
    }

    private void exigerBoutiqueValidee(Boutique boutique) {
        if (boutique.getStatut() != StatutBoutique.VALIDEE) {
            throw new ValidationException(
                    "La boutique n'est pas validée : elle ne peut pas publier ni activer d'offres.");
        }
    }

    // RG-15 : la boutique doit appartenir à l'acteur
    private Boutique boutiquePropre(Connection conn, Utilisateur acteur, long boutiqueId) throws SQLException {
        Boutique boutique = boutiqueDao.trouverParId(conn, boutiqueId)
                .orElseThrow(() -> new ValidationException("Boutique introuvable."));
        if (boutique.getProprietaireId() != acteur.getId()) {
            throw new AccesRefuseException("Cette boutique ne vous appartient pas.");
        }
        return boutique;
    }

    // RG-15 : l'offre doit appartenir à une boutique de l'acteur
    private OffreEtBoutique offrePropre(Connection conn, Utilisateur acteur, long offreId) throws SQLException {
        Offre offre = offreDao.trouverParId(conn, offreId)
                .orElseThrow(() -> new ValidationException("Offre introuvable."));
        Boutique boutique = boutiquePropre(conn, acteur, offre.getBoutiqueId());
        return new OffreEtBoutique(offre, boutique);
    }

    private record OffreEtBoutique(Offre offre, Boutique boutique) {
    }
}
