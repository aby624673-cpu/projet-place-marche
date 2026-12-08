package com.placemarche.service;

import com.placemarche.dao.BoutiqueDao;
import com.placemarche.dao.UtilisateurDao;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.Role;
import com.placemarche.modele.StatutBoutique;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public class BoutiqueService {

    private final BoutiqueDao boutiqueDao;
    private final UtilisateurDao utilisateurDao;

    public BoutiqueService(BoutiqueDao boutiqueDao, UtilisateurDao utilisateurDao) {
        this.boutiqueDao = boutiqueDao;
        this.utilisateurDao = utilisateurDao;
    }

    // EF-02 : demande d'ouverture de boutique (statut EN_ATTENTE)
    public Boutique demanderOuverture(Utilisateur acteur, String nom, String description,
                                      String coordonneesReversement) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        String nomValide = Validation.texteObligatoire(nom, "nom", 120);
        if (nomValide.length() < 3) {
            throw new ValidationException("nom", "Le nom de la boutique doit contenir au moins 3 caractères.");
        }
        String descriptionValide = Validation.texteFacultatif(description, "description", 1000);
        String coordonneesValides = Validation.texteObligatoire(
                coordonneesReversement, "coordonnées de reversement", 255);

        return Transactions.executer(conn -> {
            if (boutiqueDao.existeParNom(conn, nomValide)) {
                throw new ValidationException("nom", "Ce nom de boutique est déjà utilisé.");
            }
            Boutique nouvelle = new Boutique(acteur.getId(), nomValide, descriptionValide, coordonneesValides);
            return boutiqueDao.creer(conn, nouvelle);
        });
    }

    public List<Boutique> mesBoutiques(Utilisateur acteur) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        return Transactions.executer(conn -> boutiqueDao.trouverParProprietaire(conn, acteur.getId()));
    }

    // Écran de l'administrateur : boutiques à valider (EN_ATTENTE), suspendues...
    public List<Boutique> listerParStatut(Utilisateur acteur, StatutBoutique statut) {
        Autorisation.exigerRole(acteur, Role.ADMIN);
        return Transactions.executer(conn -> boutiqueDao.trouverParStatut(conn, statut));
    }

    // EF-03 : validation. Le propriétaire devient VENDEUR.
    public Boutique valider(Utilisateur acteur, long boutiqueId) {
        Autorisation.exigerRole(acteur, Role.ADMIN);
        return Transactions.executer(conn -> {
            Boutique boutique = charger(conn, boutiqueId);
            if (boutique.getStatut() != StatutBoutique.EN_ATTENTE) {
                throw new ValidationException("Seule une boutique en attente peut être validée.");
            }
            boutiqueDao.changerStatut(conn, boutiqueId, StatutBoutique.VALIDEE);
            Utilisateur proprietaire = utilisateurDao.trouverParId(conn, boutique.getProprietaireId())
                    .orElseThrow(() -> new ValidationException("Propriétaire introuvable."));
            if (proprietaire.getRole() == Role.CLIENT) {
                utilisateurDao.changerRole(conn, proprietaire.getId(), Role.VENDEUR);
            }
            return charger(conn, boutiqueId);
        });
    }

    // EF-03 + RG-01 : la suspension désactive toutes les offres, dans la même transaction
    public Boutique suspendre(Utilisateur acteur, long boutiqueId) {
        Autorisation.exigerRole(acteur, Role.ADMIN);
        return Transactions.executer(conn -> {
            Boutique boutique = charger(conn, boutiqueId);
            if (boutique.getStatut() != StatutBoutique.VALIDEE) {
                throw new ValidationException("Seule une boutique validée peut être suspendue.");
            }
            boutiqueDao.changerStatut(conn, boutiqueId, StatutBoutique.SUSPENDUE);
            boutiqueDao.desactiverOffres(conn, boutiqueId);
            return charger(conn, boutiqueId);
        });
    }

    // EF-03 : réactivation. Les offres restent désactivées : le vendeur les réactive lui-même.
    public Boutique reactiver(Utilisateur acteur, long boutiqueId) {
        Autorisation.exigerRole(acteur, Role.ADMIN);
        return Transactions.executer(conn -> {
            Boutique boutique = charger(conn, boutiqueId);
            if (boutique.getStatut() != StatutBoutique.SUSPENDUE) {
                throw new ValidationException("Seule une boutique suspendue peut être réactivée.");
            }
            boutiqueDao.changerStatut(conn, boutiqueId, StatutBoutique.VALIDEE);
            return charger(conn, boutiqueId);
        });
    }

    // RG-01 : seule une boutique VALIDEE peut publier des offres.
    // Sera appelée par OffreService dans sa transaction.
    public Boutique verifierBoutiqueValidee(Connection conn, long boutiqueId) throws SQLException {
        Boutique boutique = charger(conn, boutiqueId);
        if (boutique.getStatut() != StatutBoutique.VALIDEE) {
            throw new ValidationException("La boutique n'est pas validée : elle ne peut pas publier d'offres.");
        }
        return boutique;
    }

    private Boutique charger(Connection conn, long boutiqueId) throws SQLException {
        return boutiqueDao.trouverParId(conn, boutiqueId)
                .orElseThrow(() -> new ValidationException("Boutique introuvable."));
    }
}