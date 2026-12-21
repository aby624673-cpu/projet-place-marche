package com.placemarche.service;

import com.placemarche.dao.BoutiqueDao;
import com.placemarche.dao.CommandeDao;
import com.placemarche.dao.ConsultationDao;
import com.placemarche.dao.ExpeditionDao;
import com.placemarche.dao.SousCommandeDao;
import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.EvenementSuivi;
import com.placemarche.modele.Expedition;
import com.placemarche.modele.Role;
import com.placemarche.modele.SousCommande;
import com.placemarche.modele.SousCommandeVue;
import com.placemarche.modele.StatutCommande;
import com.placemarche.modele.StatutSousCommande;
import com.placemarche.modele.StatutSuivi;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;
import com.placemarche.util.Journal;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Module G : préparation, expédition et suivi des colis (EF-25 à EF-27), RG-12 et RG-13. */
public class ExpeditionService {

    private static final int ERREUR_DOUBLON_MYSQL = 1062;

    public record Suivi(Expedition expedition, List<EvenementSuivi> evenements) {
    }

    private final ExpeditionDao expeditionDao;
    private final SousCommandeDao sousCommandeDao;
    private final CommandeDao commandeDao;
    private final BoutiqueDao boutiqueDao;
    private final ConsultationDao consultationDao;
    private final Transporteur transporteur;

    public ExpeditionService(ExpeditionDao expeditionDao, SousCommandeDao sousCommandeDao, CommandeDao commandeDao,
                             BoutiqueDao boutiqueDao, ConsultationDao consultationDao, Transporteur transporteur) {
        this.expeditionDao = expeditionDao;
        this.sousCommandeDao = sousCommandeDao;
        this.commandeDao = commandeDao;
        this.boutiqueDao = boutiqueDao;
        this.consultationDao = consultationDao;
        this.transporteur = transporteur;
    }

    // ============================ le vendeur traite sa sous-commande ============================

    // RG-13 : PAYEE -> EN_PREPARATION
    public SousCommandeVue commencerPreparation(Utilisateur acteur, long sousCommandeId) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        return Transactions.executer(conn -> {
            SousCommande sc = chargerPropre(conn, acteur, sousCommandeId);
            transition(sc, StatutSousCommande.EN_PREPARATION);
            sousCommandeDao.changerStatut(conn, sousCommandeId, StatutSousCommande.EN_PREPARATION);
            return consultationDao.sousCommande(conn, sousCommandeId).orElseThrow();
        });
    }

    // EF-25 : EN_PREPARATION -> EXPEDIEE, avec transporteur et numéro de suivi
    public Expedition expedier(Utilisateur acteur, long sousCommandeId, String nomTransporteur, String numeroSuivi) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        String transporteurValide = Validation.texteObligatoire(nomTransporteur, "transporteur", 80);
        String suiviValide = Validation.texteObligatoire(numeroSuivi, "numéro de suivi", 80);
        if (!suiviValide.matches("[A-Za-z0-9][A-Za-z0-9\\-_/]{3,79}")) {
            throw new ValidationException("numéro de suivi",
                    "Le numéro de suivi doit contenir 4 à 80 caractères (lettres, chiffres, - _ /).");
        }
        return Transactions.executer(conn -> {
            SousCommande sc = chargerPropre(conn, acteur, sousCommandeId);
            transition(sc, StatutSousCommande.EXPEDIEE);
            Expedition expedition;
            try {
                expedition = expeditionDao.creer(conn, sousCommandeId, transporteurValide, suiviValide);
            } catch (SQLException e) {
                if (e.getErrorCode() == ERREUR_DOUBLON_MYSQL) {
                    throw new ValidationException("numéro de suivi", "Ce numéro de suivi est déjà utilisé.");
                }
                throw e;
            }
            expeditionDao.ajouterEvenement(conn, expedition.id(), StatutSuivi.PREPAREE,
                    "Colis préparé et remis à " + transporteurValide);
            sousCommandeDao.changerStatut(conn, sousCommandeId, StatutSousCommande.EXPEDIEE);
            return expedition;
        });
    }

    // ============================ EF-26 : événements du transporteur ============================

    /** Point d'entrée du transporteur (système externe) : ajoute un événement horodaté, dans l'ordre. */
    public EvenementSuivi mettreAJourSuivi(String numeroSuivi, StatutSuivi statut, String description) {
        if (numeroSuivi == null || numeroSuivi.isBlank() || statut == null) {
            throw new ValidationException("Numéro de suivi et statut obligatoires.");
        }
        String texte = Validation.texteFacultatif(description, "description", 255);
        return Transactions.executer(conn -> {
            Expedition expedition = expeditionDao.trouverParNumeroSuivi(conn, numeroSuivi.trim())
                    .orElseThrow(() -> new ValidationException("Numéro de suivi inconnu."));
            return appliquer(conn, expedition, statut, texte);
        });
    }

    /** Fait avancer un colis d'une étape avec le transporteur simulé (bouton de démonstration). */
    public EvenementSuivi avancerSuivi(Utilisateur acteur, long sousCommandeId) {
        Autorisation.exigerRole(acteur, Role.VENDEUR, Role.ADMIN);
        return Transactions.executer(conn -> {
            SousCommande sc = sousCommandeDao.trouverParId(conn, sousCommandeId)
                    .orElseThrow(() -> new ValidationException("Sous-commande introuvable."));
            if (acteur.getRole() == Role.VENDEUR) {
                exigerBoutiquePropre(conn, acteur, sc.getBoutiqueId());
            }
            Expedition expedition = expeditionDao.trouverParSousCommande(conn, sousCommandeId)
                    .orElseThrow(() -> new ValidationException("Cette sous-commande n'a pas encore été expédiée."));
            return avancer(conn, expedition);
        });
    }

    /** Traitement périodique : fait avancer tous les colis en cours. Renvoie le nombre d'événements produits. */
    public int avancerToutesLesExpeditions() {
        List<Expedition> enCours = Transactions.executer(conn -> expeditionDao.enCours(conn, 200));
        int produits = 0;
        for (Expedition expedition : enCours) {
            try {
                Transactions.executer(conn -> avancer(conn, expedition));
                produits++;
            } catch (RuntimeException e) {
                Journal.ecrire("Suivi : erreur sur l'expédition " + expedition.numeroSuivi() + " : " + e.getMessage());
            }
        }
        return produits;
    }

    // ============================ EF-27 : consultation ============================

    public Optional<Suivi> suivi(Utilisateur acteur, long sousCommandeId) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR, Role.ADMIN);
        return Transactions.executer(conn -> {
            SousCommandeVue vue = consultationDao.sousCommande(conn, sousCommandeId)
                    .orElseThrow(() -> new ValidationException("Sous-commande introuvable."));
            if (acteur.getRole() != Role.ADMIN) {
                boolean client = vue.clientId() == acteur.getId();
                boolean vendeur = boutiqueDao.trouverParId(conn, vue.boutiqueId())
                        .map(b -> b.getProprietaireId() == acteur.getId()).orElse(false);
                if (!client && !vendeur) {
                    throw new AccesRefuseException("Ce colis ne vous concerne pas.");
                }
            }
            return expeditionDao.trouverParSousCommande(conn, sousCommandeId)
                    .map(e -> {
                        try {
                            return new Suivi(e, expeditionDao.evenements(conn, e.id()));
                        } catch (SQLException ex) {
                            throw new com.placemarche.dao.DaoException("Lecture du suivi impossible.", ex);
                        }
                    });
        });
    }

    // ============================ règles ============================

    /** Ordre autorisé des événements d'un colis. */
    public static boolean suiviAutorise(StatutSuivi dernier, StatutSuivi nouveau) {
        return switch (dernier) {
            case PREPAREE -> nouveau == StatutSuivi.EXPEDIEE;
            case EXPEDIEE -> nouveau == StatutSuivi.EN_TRANSIT || nouveau == StatutSuivi.ECHEC;
            case EN_TRANSIT -> nouveau == StatutSuivi.LIVREE || nouveau == StatutSuivi.ECHEC;
            case ECHEC -> nouveau == StatutSuivi.EN_TRANSIT;
            case LIVREE -> false;
        };
    }

    private EvenementSuivi avancer(Connection conn, Expedition expedition) throws SQLException {
        EvenementSuivi dernier = expeditionDao.dernierEvenement(conn, expedition.id())
                .orElseThrow(() -> new ValidationException("Aucun événement de suivi."));
        Transporteur.EvenementTransport suivant = transporteur
                .prochainEvenement(expedition.numeroSuivi(), dernier.statut())
                .orElseThrow(() -> new ValidationException("Le colis est déjà livré."));
        return appliquer(conn, expedition, suivant.statut(), suivant.description());
    }

    private EvenementSuivi appliquer(Connection conn, Expedition expedition, StatutSuivi statut, String description)
            throws SQLException {
        // Verrou sur la sous-commande : deux événements simultanés sont traités l'un après l'autre
        SousCommande sc = sousCommandeDao.trouverParIdPourMiseAJour(conn, expedition.sousCommandeId())
                .orElseThrow(() -> new ValidationException("Sous-commande introuvable."));
        EvenementSuivi dernier = expeditionDao.dernierEvenement(conn, expedition.id()).orElse(null);
        if (dernier == null || !suiviAutorise(dernier.statut(), statut)) {
            throw new ValidationException("Événement de suivi refusé : "
                    + (dernier == null ? "aucun suivi" : dernier.statut() + " vers " + statut) + ".");
        }
        EvenementSuivi evenement = expeditionDao.ajouterEvenement(conn, expedition.id(), statut,
                description == null || description.isBlank() ? statut.name() : description);
        if (statut == StatutSuivi.LIVREE) {
            livrer(conn, sc);
        }
        return evenement;
    }

    // RG-12 : la commande est LIVREE quand toutes ses sous-commandes le sont
    private void livrer(Connection conn, SousCommande sc) throws SQLException {
        transition(sc, StatutSousCommande.LIVREE);
        sousCommandeDao.changerStatut(conn, sc.getId(), StatutSousCommande.LIVREE);
        List<SousCommande> toutes = new ArrayList<>(sousCommandeDao.trouverParCommande(conn, sc.getCommandeId()));
        boolean tout = !toutes.isEmpty();
        for (SousCommande autre : toutes) {
            if (autre.getStatut() != StatutSousCommande.LIVREE) {
                tout = false;
            }
        }
        if (tout) {
            commandeDao.changerStatut(conn, sc.getCommandeId(), StatutCommande.LIVREE);
        }
    }

    // RG-13 : toute transition hors de l'ordre est refusée
    private void transition(SousCommande sc, StatutSousCommande nouveau) {
        try {
            sc.changerStatut(nouveau);
        } catch (IllegalStateException e) {
            throw new ValidationException("Opération impossible : la sous-commande est « " + sc.getStatut()
                    + " » et ne peut pas passer à « " + nouveau + " ».");
        }
    }

    // RG-15 : un vendeur ne touche que les sous-commandes de ses boutiques
    private SousCommande chargerPropre(Connection conn, Utilisateur acteur, long sousCommandeId)
            throws SQLException {
        SousCommande sc = sousCommandeDao.trouverParIdPourMiseAJour(conn, sousCommandeId)
                .orElseThrow(() -> new ValidationException("Sous-commande introuvable."));
        exigerBoutiquePropre(conn, acteur, sc.getBoutiqueId());
        return sc;
    }

    private void exigerBoutiquePropre(Connection conn, Utilisateur acteur, long boutiqueId) throws SQLException {
        Boutique boutique = boutiqueDao.trouverParId(conn, boutiqueId)
                .orElseThrow(() -> new ValidationException("Boutique introuvable."));
        if (boutique.getProprietaireId() != acteur.getId()) {
            throw new AccesRefuseException("Cette sous-commande ne concerne pas votre boutique.");
        }
    }
}
