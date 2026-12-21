package com.placemarche.service;

import com.placemarche.dao.CommandeDao;
import com.placemarche.dao.LigneCommandeDao;
import com.placemarche.dao.PaiementDao;
import com.placemarche.dao.SousCommandeDao;
import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.Commande;
import com.placemarche.modele.LigneCommande;
import com.placemarche.modele.Paiement;
import com.placemarche.modele.Role;
import com.placemarche.modele.SousCommande;
import com.placemarche.modele.StatutCommande;
import com.placemarche.modele.StatutPaiement;
import com.placemarche.modele.StatutSousCommande;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;
import com.placemarche.util.Journal;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Module F : paiement via la passerelle, confirmation idempotente (RG-10), remboursement (EF-24). */
public class PaiementService {

    private final PaiementDao paiementDao;
    private final CommandeDao commandeDao;
    private final SousCommandeDao sousCommandeDao;
    private final LigneCommandeDao ligneCommandeDao;
    private final StockService stockService;
    private final PasserellePaiement passerelle;

    public PaiementService(PaiementDao paiementDao, CommandeDao commandeDao, SousCommandeDao sousCommandeDao,
                           LigneCommandeDao ligneCommandeDao, StockService stockService,
                           PasserellePaiement passerelle) {
        this.paiementDao = paiementDao;
        this.commandeDao = commandeDao;
        this.sousCommandeDao = sousCommandeDao;
        this.ligneCommandeDao = ligneCommandeDao;
        this.stockService = stockService;
        this.passerelle = passerelle;
    }

    // ============================ EF-20 : paiement ============================

    public Paiement payer(Utilisateur acteur, long commandeId, PasserellePaiement.Carte carte) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        if (carte == null) {
            throw new ValidationException("carte", "Les informations de carte bancaire sont obligatoires.");
        }

        // Étape 1 : on vérifie la commande (sous verrou) et on trace la tentative de paiement
        Paiement initie = Transactions.executer(conn -> {
            Commande commande = commandeDao.trouverParIdPourMiseAJour(conn, commandeId)
                    .orElseThrow(() -> new ValidationException("Commande introuvable."));
            if (commande.getClientId() != acteur.getId()) {
                throw new AccesRefuseException("Cette commande ne vous appartient pas.");
            }
            if (commande.getStatut() != StatutCommande.EN_ATTENTE) {
                throw new ValidationException("Cette commande ne peut plus être payée (statut : "
                        + commande.getStatut() + ").");
            }
            if (commande.estExpiree()) {
                throw new ValidationException(
                        "Cette commande a expiré (15 minutes) : recréez-la depuis votre panier.");
            }
            // Le montant vient toujours de la base, jamais de l'écran
            return paiementDao.creer(conn, commandeId, "TXN-" + UUID.randomUUID(), commande.getTotal());
        });

        // Étape 2 : appel de la passerelle, hors transaction SQL (pas de verrou gardé pendant un appel externe)
        PasserellePaiement.Transaction debit = passerelle.debiter(initie.idTransaction(), initie.montant(), carte);
        if (debit.statut() != StatutPaiement.REUSSI) {
            Transactions.executer(conn -> {
                paiementDao.changerStatut(conn, initie.id(), StatutPaiement.ECHOUE);
                return null;
            });
            throw new ValidationException("carte", debit.message());
        }

        // Étape 3 : vérification auprès de la passerelle puis mise à jour de la commande
        Paiement resultat = confirmer(initie.idTransaction());
        if (resultat.statut() != StatutPaiement.REUSSI) {
            throw new ValidationException("Le paiement n'a pas pu être finalisé : la commande n'était plus payable. "
                    + "Le montant a été remboursé.");
        }
        return resultat;
    }

    // ============================ EF-21 + RG-10 : confirmation idempotente ============================

    public Paiement confirmer(String idTransaction) {
        if (idTransaction == null || idTransaction.isBlank()) {
            throw new ValidationException("Identifiant de transaction manquant.");
        }
        // EF-21 : on interroge la passerelle avant de toucher à la commande
        PasserellePaiement.Transaction distant = passerelle.consulter(idTransaction);

        return Transactions.executer(conn -> {
            Paiement paiement = paiementDao.trouverParTransactionPourMiseAJour(conn, idTransaction)
                    .orElseThrow(() -> new ValidationException("Transaction inconnue."));
            // RG-10 : déjà traitée -> aucun nouvel effet
            if (paiement.statut() == StatutPaiement.REUSSI || paiement.statut() == StatutPaiement.REMBOURSE) {
                return paiement;
            }
            if (distant.statut() != StatutPaiement.REUSSI) {
                if (paiement.statut() == StatutPaiement.INITIE && distant.statut() == StatutPaiement.ECHOUE) {
                    paiementDao.changerStatut(conn, paiement.id(), StatutPaiement.ECHOUE);
                }
                return relire(conn, idTransaction);
            }
            if (distant.montant().compareTo(paiement.montant()) != 0) {
                // Montant encaissé différent du montant dû : on refuse et on rembourse
                passerelle.rembourser(idTransaction);
                paiementDao.changerStatut(conn, paiement.id(), StatutPaiement.REMBOURSE);
                Journal.ecrire("ALERTE PAIEMENT : montant incohérent pour " + idTransaction + ", remboursé");
                return relire(conn, idTransaction);
            }

            Commande commande = commandeDao.trouverParIdPourMiseAJour(conn, paiement.commandeId())
                    .orElseThrow(() -> new ValidationException("Commande introuvable."));
            if (commande.getStatut() != StatutCommande.EN_ATTENTE) {
                // Payée trop tard (expirée, annulée) ou déjà payée par une autre tentative : on rembourse
                passerelle.rembourser(idTransaction);
                paiementDao.changerStatut(conn, paiement.id(), StatutPaiement.REMBOURSE);
                Journal.ecrire("PAIEMENT TARDIF remboursé : " + idTransaction + " (commande " + commande.getNumero()
                        + ", statut " + commande.getStatut() + ")");
                return relire(conn, idTransaction);
            }

            // EF-14 : la réservation devient une sortie définitive de stock
            for (LigneCommande ligne : lignesTriees(conn, commande.getId())) {
                stockService.sortir(conn, ligne.getOffreId(), ligne.getQuantite(), commande.getClientId(),
                        "Paiement de la commande " + commande.getNumero());
            }
            commandeDao.changerStatut(conn, commande.getId(), StatutCommande.PAYEE);
            sousCommandeDao.changerStatutParCommande(conn, commande.getId(), StatutSousCommande.PAYEE);
            paiementDao.changerStatut(conn, paiement.id(), StatutPaiement.REUSSI);
            Journal.ecrire("E-MAIL (simulé) au client n°" + commande.getClientId() + " : paiement reçu pour la commande "
                    + commande.getNumero());
            return relire(conn, idTransaction);
        });
    }

    // ============================ EF-24 : remboursement ============================

    /**
     * Rembourse le paiement réussi d'une commande, dans la transaction de l'annulation (RG-11).
     * Ne fait rien si la commande n'a pas été payée.
     */
    public void rembourserDansTransaction(Connection conn, Commande commande) throws SQLException {
        Optional<Paiement> paiement = paiementDao.trouverReussiParCommandePourMiseAJour(conn, commande.getId());
        if (paiement.isEmpty()) {
            return;
        }
        PasserellePaiement.Transaction t = passerelle.rembourser(paiement.get().idTransaction());
        if (t.statut() != StatutPaiement.REMBOURSE) {
            throw new ValidationException("Le remboursement a été refusé par la passerelle : "
                    + "l'annulation est impossible pour le moment.");
        }
        paiementDao.changerStatut(conn, paiement.get().id(), StatutPaiement.REMBOURSE);
        Journal.ecrire("REMBOURSEMENT total de " + paiement.get().montant() + " pour la commande "
                + commande.getNumero());
    }

    public List<Paiement> paiementsDe(Utilisateur acteur, long commandeId) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR, Role.ADMIN);
        return Transactions.executer(conn -> {
            Commande commande = commandeDao.trouverParId(conn, commandeId)
                    .orElseThrow(() -> new ValidationException("Commande introuvable."));
            if (acteur.getRole() != Role.ADMIN && commande.getClientId() != acteur.getId()) {
                throw new AccesRefuseException("Cette commande ne vous appartient pas.");
            }
            return paiementDao.trouverParCommande(conn, commandeId);
        });
    }

    // ============================ outils privés ============================

    private Paiement relire(Connection conn, String idTransaction) throws SQLException {
        return paiementDao.trouverParTransactionPourMiseAJour(conn, idTransaction).orElseThrow();
    }

    // Même ordre (identifiant d'offre croissant) que la réservation : pas d'interblocage
    private List<LigneCommande> lignesTriees(Connection conn, long commandeId) throws SQLException {
        List<SousCommande> sousCommandes = sousCommandeDao.trouverParCommande(conn, commandeId);
        List<Long> ids = new ArrayList<>();
        for (SousCommande sc : sousCommandes) {
            ids.add(sc.getId());
        }
        List<LigneCommande> lignes = new ArrayList<>(ligneCommandeDao.trouverParSousCommandes(conn, ids));
        lignes.sort(Comparator.comparingLong(LigneCommande::getOffreId));
        return lignes;
    }
}
