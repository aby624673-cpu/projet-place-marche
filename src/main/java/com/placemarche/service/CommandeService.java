package com.placemarche.service;

import com.placemarche.dao.AdresseDao;
import com.placemarche.dao.BoutiqueDao;
import com.placemarche.dao.CommandeDao;
import com.placemarche.dao.LigneCommandeDao;
import com.placemarche.dao.OffreDao;
import com.placemarche.dao.PanierDao;
import com.placemarche.dao.SousCommandeDao;
import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.Adresse;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.Commande;
import com.placemarche.modele.LigneCommande;
import com.placemarche.modele.LignePanier;
import com.placemarche.modele.Offre;
import com.placemarche.modele.Panier;
import com.placemarche.modele.Role;
import com.placemarche.modele.SousCommande;
import com.placemarche.modele.StatutCommande;
import com.placemarche.modele.StatutSousCommande;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class CommandeService {

    private static final int LOT_EXPIRATION = 100;

    private final CommandeDao commandeDao;
    private final SousCommandeDao sousCommandeDao;
    private final LigneCommandeDao ligneCommandeDao;
    private final PanierDao panierDao;
    private final AdresseDao adresseDao;
    private final OffreDao offreDao;
    private final BoutiqueDao boutiqueDao;
    private final StockService stockService;
    private final CommissionService commissionService;
    private final PaiementService paiementService;      // null : l'annulation d'une commande payée est refusée

    public CommandeService(CommandeDao commandeDao, SousCommandeDao sousCommandeDao,
                           LigneCommandeDao ligneCommandeDao, PanierDao panierDao, AdresseDao adresseDao,
                           OffreDao offreDao, BoutiqueDao boutiqueDao, StockService stockService,
                           CommissionService commissionService) {
        this(commandeDao, sousCommandeDao, ligneCommandeDao, panierDao, adresseDao, offreDao, boutiqueDao,
                stockService, commissionService, null);
    }

    public CommandeService(CommandeDao commandeDao, SousCommandeDao sousCommandeDao,
                           LigneCommandeDao ligneCommandeDao, PanierDao panierDao, AdresseDao adresseDao,
                           OffreDao offreDao, BoutiqueDao boutiqueDao, StockService stockService,
                           CommissionService commissionService, PaiementService paiementService) {
        this.commandeDao = commandeDao;
        this.sousCommandeDao = sousCommandeDao;
        this.ligneCommandeDao = ligneCommandeDao;
        this.panierDao = panierDao;
        this.adresseDao = adresseDao;
        this.offreDao = offreDao;
        this.boutiqueDao = boutiqueDao;
        this.stockService = stockService;
        this.commissionService = commissionService;
        this.paiementService = paiementService;
    }

    // ============================ EF-17 : création de la commande ============================

    public Commande creerDepuisPanier(Utilisateur acteur, long adresseId) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);

        return Transactions.executer(conn -> {
            Adresse adresse = adresseDao.trouverParId(conn, adresseId)
                    .filter(a -> a.getUtilisateurId() == acteur.getId())
                    .orElseThrow(() -> new ValidationException("adresse",
                            "Veuillez choisir une adresse de livraison valide."));
            Panier panier = panierDao.trouverParUtilisateur(conn, acteur.getId())
                    .orElseThrow(() -> new ValidationException("Votre panier est vide."));
            List<LignePanier> lignesPanier = panierDao.trouverLignes(conn, panier.getId());
            if (lignesPanier.isEmpty()) {
                throw new ValidationException("Votre panier est vide.");
            }

            // RG-07 : on traite toujours les offres dans l'ordre de leur identifiant.
            // Deux commandes concurrentes verrouillent donc dans le même ordre : pas d'interblocage.
            List<LignePanier> triees = new ArrayList<>(lignesPanier);
            triees.sort(Comparator.comparingLong(LignePanier::getOffreId));

            Map<Long, SousCommande> parBoutique = new LinkedHashMap<>();
            for (LignePanier lignePanier : triees) {
                // Verrou sur l'offre : on lit son prix et son état actuels, pas ceux du panier
                Offre offre = offreDao.trouverParIdPourMiseAJour(conn, lignePanier.getOffreId())
                        .orElseThrow(() -> new ValidationException("Un article de votre panier n'existe plus."));
                if (!offre.isActif()) {
                    throw new ValidationException(
                            "Un article de votre panier n'est plus disponible à la vente. Retirez-le puis réessayez.");
                }
                // RG-03 / RG-07 : réservation atomique. Lève StockInsuffisantException si le stock manque.
                stockService.reserver(conn, offre.getId(), lignePanier.getQuantite(), acteur.getId(),
                        "Réservation pour une commande");

                // RG-05 : le prix et le taux sont figés dans la ligne de commande
                BigDecimal taux = commissionService.tauxApplicable(conn, offre.getId());
                LigneCommande ligne = new LigneCommande(offre.getId(), lignePanier.getQuantite(),
                        offre.getPrix(), taux);
                ligne.calculerCommission();                                          // RG-09

                parBoutique.computeIfAbsent(offre.getBoutiqueId(), idBoutique -> new SousCommande(idBoutique))
                        .getLignes().add(ligne);
            }

            // Une sous-commande par vendeur (EF-17)
            Commande commande = new Commande(genererNumero(), acteur.getId(), adresse.getId());
            for (SousCommande sousCommande : parBoutique.values()) {
                sousCommande.calculerMontants();
                commande.getSousCommandes().add(sousCommande);
            }
            commande.calculerTotal();

            commandeDao.creer(conn, commande);
            for (SousCommande sousCommande : commande.getSousCommandes()) {
                sousCommande.setCommandeId(commande.getId());
                sousCommandeDao.creer(conn, sousCommande);
                for (LigneCommande ligne : sousCommande.getLignes()) {
                    ligne.setSousCommandeId(sousCommande.getId());
                    ligneCommandeDao.creer(conn, ligne);
                }
            }

            panierDao.vider(conn, panier.getId());
            panierDao.toucher(conn, panier.getId());
            return commande;
        });
    }

    // ============================ EF-18 : consultation ============================

    public List<Commande> mesCommandes(Utilisateur acteur, int page, int taille) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        int limite = Validation.taillePage(taille);
        int decalage = Validation.decalage(page, taille);
        return Transactions.executer(conn -> commandeDao.trouverParClient(conn, acteur.getId(), limite, decalage));
    }

    public Commande detail(Utilisateur acteur, long commandeId) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        return Transactions.executer(conn -> {
            Commande commande = commandeDao.trouverParId(conn, commandeId)
                    .orElseThrow(() -> new ValidationException("Commande introuvable."));
            exigerProprietaire(commande, acteur);
            remplir(conn, commande);
            return commande;
        });
    }

    // RG-15 : un vendeur ne voit que les sous-commandes de sa propre boutique
    public List<SousCommande> sousCommandesDeLaBoutique(Utilisateur acteur, long boutiqueId, int page,
                                                        int taille) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        int limite = Validation.taillePage(taille);
        int decalage = Validation.decalage(page, taille);
        return Transactions.executer(conn -> {
            Boutique boutique = boutiqueDao.trouverParId(conn, boutiqueId)
                    .orElseThrow(() -> new ValidationException("Boutique introuvable."));
            if (boutique.getProprietaireId() != acteur.getId()) {
                throw new AccesRefuseException("Cette boutique ne vous appartient pas.");
            }
            List<SousCommande> sousCommandes = sousCommandeDao.trouverParBoutique(conn, boutiqueId, limite, decalage);
            rattacherLignes(conn, sousCommandes);
            return sousCommandes;
        });
    }

    // ============================ EF-19 + RG-11 : annulation ============================

    public Commande annuler(Utilisateur acteur, long commandeId) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        return Transactions.executer(conn -> {
            Commande commande = commandeDao.trouverParIdPourMiseAJour(conn, commandeId)
                    .orElseThrow(() -> new ValidationException("Commande introuvable."));
            exigerProprietaire(commande, acteur);
            remplir(conn, commande);

            if (commande.getStatut() == StatutCommande.ANNULEE) {
                throw new ValidationException("Cette commande est déjà annulée.");
            }
            if (commande.getStatut() == StatutCommande.EXPIREE) {
                throw new ValidationException("Cette commande a expiré : le stock a déjà été libéré.");
            }
            // RG-11 : impossible si une sous-commande est EXPEDIEE ou LIVREE
            if (!commande.peutEtreAnnulee()) {
                throw new ValidationException(
                        "Cette commande ne peut plus être annulée : une partie a déjà été expédiée.");
            }
            if (commande.getStatut() == StatutCommande.PAYEE) {
                if (paiementService == null) {
                    throw new ValidationException(
                            "L'annulation d'une commande payée (avec remboursement) n'est pas disponible.");
                }
                // EF-24 : remboursement total, puis la marchandise non expédiée revient en stock
                paiementService.rembourserDansTransaction(conn, commande);
                retournerEnStock(conn, commande, acteur.getId());
            } else {
                libererStock(conn, commande, acteur.getId(), "Annulation par le client");
            }
            commandeDao.changerStatut(conn, commandeId, StatutCommande.ANNULEE);
            sousCommandeDao.changerStatutParCommande(conn, commandeId, StatutSousCommande.ANNULEE);
            return relire(conn, commandeId);
        });
    }

    // ============================ RG-06 : expiration après 15 minutes ============================

    // Appelée régulièrement par ExpirationScheduler. Renvoie le nombre de commandes expirées.
    public int expirerCommandesNonPayees() {
        List<Long> ids = Transactions.executer(conn -> commandeDao.trouverIdsExpires(conn, LocalDateTime.now(), LOT_EXPIRATION));
        int expirees = 0;
        for (long id : ids) {
            if (expirerUne(id)) {
                expirees++;
            }
        }
        return expirees;
    }

    private boolean expirerUne(long commandeId) {
        return Transactions.executer(conn -> {
            Optional<Commande> trouvee = commandeDao.trouverParIdPourMiseAJour(conn, commandeId);
            // On revérifie sous verrou : la commande a pu être payée ou annulée entre-temps
            if (trouvee.isEmpty() || trouvee.get().getStatut() != StatutCommande.EN_ATTENTE) {
                return false;
            }
            Commande commande = trouvee.get();
            if (!LocalDateTime.now().isAfter(commande.getDateExpiration())) {
                return false;
            }
            remplir(conn, commande);
            libererStock(conn, commande, null, "Expiration de la commande (RG-06)");
            commandeDao.changerStatut(conn, commandeId, StatutCommande.EXPIREE);
            sousCommandeDao.changerStatutParCommande(conn, commandeId, StatutSousCommande.ANNULEE);
            return true;
        });
    }

    // ============================ outils privés ============================

    private String genererNumero() {
        return "CMD-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    // RG-15 : un client n'accède qu'à ses propres commandes
    private void exigerProprietaire(Commande commande, Utilisateur acteur) {
        if (commande.getClientId() != acteur.getId()) {
            throw new AccesRefuseException("Cette commande ne vous appartient pas.");
        }
    }

    // Les offres sont libérées dans l'ordre de leur identifiant, comme à la réservation
    private void libererStock(Connection conn, Commande commande, Long utilisateurId, String commentaire)
            throws SQLException {
        List<LigneCommande> lignes = new ArrayList<>();
        for (SousCommande sousCommande : commande.getSousCommandes()) {
            lignes.addAll(sousCommande.getLignes());
        }
        lignes.sort(Comparator.comparingLong(LigneCommande::getOffreId));
        for (LigneCommande ligne : lignes) {
            stockService.liberer(conn, ligne.getOffreId(), ligne.getQuantite(), utilisateurId, commentaire);
        }
    }

    private void retournerEnStock(Connection conn, Commande commande, Long utilisateurId) throws SQLException {
        List<LigneCommande> lignes = new ArrayList<>();
        for (SousCommande sousCommande : commande.getSousCommandes()) {
            lignes.addAll(sousCommande.getLignes());
        }
        lignes.sort(Comparator.comparingLong(LigneCommande::getOffreId));
        for (LigneCommande ligne : lignes) {
            stockService.reintegrer(conn, ligne.getOffreId(), ligne.getQuantite(), utilisateurId,
                    "Annulation d'une commande payée : retour en stock");
        }
    }

    private void remplir(Connection conn, Commande commande) throws SQLException {
        List<SousCommande> sousCommandes = sousCommandeDao.trouverParCommande(conn, commande.getId());
        rattacherLignes(conn, sousCommandes);
        commande.setSousCommandes(sousCommandes);
    }

    // Deux requêtes en tout, quel que soit le nombre de sous-commandes
    private void rattacherLignes(Connection conn, List<SousCommande> sousCommandes) throws SQLException {
        if (sousCommandes.isEmpty()) {
            return;
        }
        Map<Long, SousCommande> parId = new LinkedHashMap<>();
        for (SousCommande sousCommande : sousCommandes) {
            parId.put(sousCommande.getId(), sousCommande);
        }
        for (LigneCommande ligne : ligneCommandeDao.trouverParSousCommandes(conn, new ArrayList<>(parId.keySet()))) {
            parId.get(ligne.getSousCommandeId()).getLignes().add(ligne);
        }
    }

    private Commande relire(Connection conn, long commandeId) throws SQLException {
        Commande commande = commandeDao.trouverParId(conn, commandeId).orElseThrow();
        remplir(conn, commande);
        return commande;
    }
}