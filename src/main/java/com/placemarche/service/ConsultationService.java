package com.placemarche.service;

import com.placemarche.dao.AdresseDao;
import com.placemarche.dao.BoutiqueDao;
import com.placemarche.dao.CommandeDao;
import com.placemarche.dao.ConsultationDao;
import com.placemarche.dao.ExpeditionDao;
import com.placemarche.dao.PaiementDao;
import com.placemarche.dao.UtilisateurDao;
import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.AlerteExpiration;
import com.placemarche.modele.Adresse;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.Commande;
import com.placemarche.modele.DocFacture;
import com.placemarche.modele.DocSousCommande;
import com.placemarche.modele.Expedition;
import com.placemarche.modele.LigneVue;
import com.placemarche.modele.OffreProduit;
import com.placemarche.modele.Paiement;
import com.placemarche.modele.Role;
import com.placemarche.modele.SousCommandeVue;
import com.placemarche.modele.StatutCommande;
import com.placemarche.modele.StatutPaiement;
import com.placemarche.modele.StatutSousCommande;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** Lectures avec libellés (affichage) et données des documents imprimables (EF-32), avec contrôle d'accès. */
public class ConsultationService {

    private final ConsultationDao consultationDao;
    private final CommandeDao commandeDao;
    private final AdresseDao adresseDao;
    private final UtilisateurDao utilisateurDao;
    private final BoutiqueDao boutiqueDao;
    private final PaiementDao paiementDao;
    private final ExpeditionDao expeditionDao;

    public ConsultationService(ConsultationDao consultationDao, CommandeDao commandeDao, AdresseDao adresseDao,
                               UtilisateurDao utilisateurDao, BoutiqueDao boutiqueDao, PaiementDao paiementDao,
                               ExpeditionDao expeditionDao) {
        this.consultationDao = consultationDao;
        this.commandeDao = commandeDao;
        this.adresseDao = adresseDao;
        this.utilisateurDao = utilisateurDao;
        this.boutiqueDao = boutiqueDao;
        this.paiementDao = paiementDao;
        this.expeditionDao = expeditionDao;
    }

    // ---------------- côté client ----------------

    public List<LigneVue> lignesDeMaCommande(Utilisateur acteur, long commandeId) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        return Transactions.executer(conn -> {
            commandeDuClient(conn, acteur, commandeId);
            return consultationDao.lignesDeCommande(conn, commandeId);
        });
    }

    public List<SousCommandeVue> sousCommandesDeMaCommande(Utilisateur acteur, long commandeId) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        return Transactions.executer(conn -> {
            commandeDuClient(conn, acteur, commandeId);
            return consultationDao.sousCommandesDeCommande(conn, commandeId);
        });
    }

    // ---------------- côté vendeur ----------------

    // EF-18 : le vendeur consulte les sous-commandes de sa boutique (statut = null : toutes)
    public List<SousCommandeVue> sousCommandesDeLaBoutique(Utilisateur acteur, long boutiqueId,
                                                           StatutSousCommande statut, int page, int taille) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        int limite = Validation.taillePage(taille);
        int decalage = Validation.decalage(page, taille);
        return Transactions.executer(conn -> {
            boutiquePropre(conn, acteur, boutiqueId);
            return consultationDao.sousCommandesDeBoutique(conn, boutiqueId, statut, limite, decalage);
        });
    }

    // EF-08 / EF-13 : offres de sa boutique avec le nom du produit
    public List<OffreProduit> mesOffres(Utilisateur acteur, long boutiqueId, int page, int taille) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        int limite = Validation.taillePage(taille);
        int decalage = Validation.decalage(page, taille);
        return Transactions.executer(conn -> {
            boutiquePropre(conn, acteur, boutiqueId);
            return consultationDao.offresDeBoutique(conn, boutiqueId, limite, decalage);
        });
    }

    /** Produits expirés (ou qui expirent dans 7 jours) de toutes les boutiques du vendeur, encore en vente. */
    public AlerteExpiration alertesExpiration(Utilisateur acteur) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        return Transactions.executer(conn -> {
            java.util.List<OffreProduit> expirees = new java.util.ArrayList<>();
            java.util.List<OffreProduit> bientot = new java.util.ArrayList<>();
            for (Boutique b : boutiqueDao.trouverParProprietaire(conn, acteur.getId())) {
                alertesDeLaBoutique(conn, b.getId(), expirees, bientot);
            }
            return new AlerteExpiration(expirees, bientot);
        });
    }

    AlerteExpiration alertesBoutique(Connection conn, long boutiqueId) throws SQLException {
        java.util.List<OffreProduit> expirees = new java.util.ArrayList<>();
        java.util.List<OffreProduit> bientot = new java.util.ArrayList<>();
        alertesDeLaBoutique(conn, boutiqueId, expirees, bientot);
        return new AlerteExpiration(expirees, bientot);
    }

    private void alertesDeLaBoutique(Connection conn, long boutiqueId, java.util.List<OffreProduit> expirees,
                                     java.util.List<OffreProduit> bientot) throws SQLException {
        for (OffreProduit op : consultationDao.offresExpirant(conn, boutiqueId, java.time.LocalDate.now().plusDays(7))) {
            (op.offre().isExpiree() ? expirees : bientot).add(op);
        }
    }

    public List<LigneVue> lignesDeMaSousCommande(Utilisateur acteur, long sousCommandeId) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        return Transactions.executer(conn -> {
            sousCommandePropre(conn, acteur, sousCommandeId);
            return consultationDao.lignesDeSousCommande(conn, sousCommandeId);
        });
    }

    // ---------------- documents imprimables (EF-32) ----------------

    public DocFacture facture(Utilisateur acteur, long commandeId) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        return Transactions.executer(conn -> {
            Commande commande = commandeDuClient(conn, acteur, commandeId);
            if (commande.getStatut() != StatutCommande.PAYEE && commande.getStatut() != StatutCommande.LIVREE) {
                throw new ValidationException("La facture n'est disponible qu'après le paiement de la commande.");
            }
            Adresse adresse = adresseDao.trouverParId(conn, commande.getAdresseLivraisonId()).orElse(null);
            Paiement paiement = null;
            for (Paiement p : paiementDao.trouverParCommande(conn, commandeId)) {
                if (p.statut() == StatutPaiement.REUSSI) {
                    paiement = p;
                }
            }
            return new DocFacture(commande, acteur, adresse, consultationDao.lignesDeCommande(conn, commandeId),
                    paiement);
        });
    }

    public DocSousCommande bonDePreparation(Utilisateur acteur, long sousCommandeId) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        return Transactions.executer(conn -> {
            SousCommandeVue vue = sousCommandePropre(conn, acteur, sousCommandeId);
            if (vue.statut() == StatutSousCommande.EN_ATTENTE || vue.statut() == StatutSousCommande.ANNULEE) {
                throw new ValidationException("Ce bon n'est disponible que pour une sous-commande payée.");
            }
            return assembler(conn, vue, false);
        });
    }

    public DocSousCommande etiquetteExpedition(Utilisateur acteur, long sousCommandeId) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        return Transactions.executer(conn -> {
            SousCommandeVue vue = sousCommandePropre(conn, acteur, sousCommandeId);
            return assembler(conn, vue, true);
        });
    }

    private DocSousCommande assembler(Connection conn, SousCommandeVue vue, boolean expeditionObligatoire)
            throws SQLException {
        Commande commande = commandeDao.trouverParId(conn, vue.commandeId())
                .orElseThrow(() -> new ValidationException("Commande introuvable."));
        Adresse adresse = adresseDao.trouverParId(conn, commande.getAdresseLivraisonId()).orElse(null);
        Utilisateur client = utilisateurDao.trouverParId(conn, vue.clientId()).orElse(null);
        Expedition expedition = expeditionDao.trouverParSousCommande(conn, vue.id()).orElse(null);
        if (expeditionObligatoire && expedition == null) {
            throw new ValidationException("Créez d'abord l'expédition pour imprimer l'étiquette.");
        }
        return new DocSousCommande(vue, client, adresse, consultationDao.lignesDeSousCommande(conn, vue.id()),
                expedition);
    }

    // ---------------- contrôles d'accès (RG-15) ----------------

    private Commande commandeDuClient(Connection conn, Utilisateur acteur, long commandeId) throws SQLException {
        Commande commande = commandeDao.trouverParId(conn, commandeId)
                .orElseThrow(() -> new ValidationException("Commande introuvable."));
        if (commande.getClientId() != acteur.getId()) {
            throw new AccesRefuseException("Cette commande ne vous appartient pas.");
        }
        return commande;
    }

    private Boutique boutiquePropre(Connection conn, Utilisateur acteur, long boutiqueId) throws SQLException {
        Boutique boutique = boutiqueDao.trouverParId(conn, boutiqueId)
                .orElseThrow(() -> new ValidationException("Boutique introuvable."));
        if (boutique.getProprietaireId() != acteur.getId()) {
            throw new AccesRefuseException("Cette boutique ne vous appartient pas.");
        }
        return boutique;
    }

    private SousCommandeVue sousCommandePropre(Connection conn, Utilisateur acteur, long sousCommandeId)
            throws SQLException {
        SousCommandeVue vue = consultationDao.sousCommande(conn, sousCommandeId)
                .orElseThrow(() -> new ValidationException("Sous-commande introuvable."));
        boutiquePropre(conn, acteur, vue.boutiqueId());
        return vue;
    }
}
