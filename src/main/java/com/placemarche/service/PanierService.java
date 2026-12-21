package com.placemarche.service;

import com.placemarche.dao.OffreDao;
import com.placemarche.dao.PanierDao;
import com.placemarche.modele.LignePanier;
import com.placemarche.modele.Offre;
import com.placemarche.modele.Panier;
import com.placemarche.modele.Role;
import com.placemarche.modele.StockInsuffisantException;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class PanierService {

    private static final int ERREUR_DOUBLON_MYSQL = 1062;
    private static final int QUANTITE_MAX = 999;
    private static final int NB_LIGNES_MAX = 50;

    private final PanierDao panierDao;
    private final OffreDao offreDao;

    public PanierService(PanierDao panierDao, OffreDao offreDao) {
        this.panierDao = panierDao;
        this.offreDao = offreDao;
    }

    // EF-16 : consultation du panier (créé à la demande), avec ses lignes et leurs offres
    public Panier consulter(Utilisateur acteur) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        return Transactions.executer(conn -> charger(conn, panierDe(conn, acteur)));
    }

    // EF-16 + RG-04 : ajout d'une offre. Les quantités s'additionnent si l'offre est déjà dans le panier.
    public Panier ajouter(Utilisateur acteur, long offreId, int quantite) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        int q = validerQuantite(quantite);
        return Transactions.executer(conn -> {
            Panier panier = panierDe(conn, acteur);
            Offre offre = offreActive(conn, offreId);
            List<LignePanier> lignes = panierDao.trouverLignes(conn, panier.getId());
            Optional<LignePanier> existante = lignes.stream()
                    .filter(l -> l.getOffreId() == offreId)
                    .findFirst();

            int quantiteTotale = q + existante.map(LignePanier::getQuantite).orElse(0);
            verifierQuantite(offre, quantiteTotale);                       // RG-04

            if (existante.isPresent()) {
                panierDao.modifierQuantite(conn, panier.getId(), offreId, quantiteTotale);
            } else {
                if (lignes.size() >= NB_LIGNES_MAX) {
                    throw new ValidationException("Un panier accepte au maximum " + NB_LIGNES_MAX
                            + " articles différents.");
                }
                panierDao.ajouterLigne(conn, panier.getId(), offreId, q);
            }
            panierDao.toucher(conn, panier.getId());
            return charger(conn, panier);
        });
    }

    // EF-16 + RG-04 : nouvelle quantité (et non un ajout)
    public Panier modifierQuantite(Utilisateur acteur, long offreId, int nouvelleQuantite) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        int q = validerQuantite(nouvelleQuantite);
        return Transactions.executer(conn -> {
            Panier panier = panierDe(conn, acteur);
            boolean dansLePanier = panierDao.trouverLignes(conn, panier.getId()).stream()
                    .anyMatch(l -> l.getOffreId() == offreId);
            if (!dansLePanier) {
                throw new ValidationException("Cet article n'est pas dans votre panier.");
            }
            Offre offre = offreActive(conn, offreId);
            verifierQuantite(offre, q);                                    // RG-04
            panierDao.modifierQuantite(conn, panier.getId(), offreId, q);
            panierDao.toucher(conn, panier.getId());
            return charger(conn, panier);
        });
    }

    public Panier retirer(Utilisateur acteur, long offreId) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        return Transactions.executer(conn -> {
            Panier panier = panierDe(conn, acteur);
            if (!panierDao.supprimerLigne(conn, panier.getId(), offreId)) {
                throw new ValidationException("Cet article n'est pas dans votre panier.");
            }
            panierDao.toucher(conn, panier.getId());
            return charger(conn, panier);
        });
    }

    public Panier vider(Utilisateur acteur) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        return Transactions.executer(conn -> {
            Panier panier = panierDe(conn, acteur);
            panierDao.vider(conn, panier.getId());
            panierDao.toucher(conn, panier.getId());
            return charger(conn, panier);
        });
    }

    // ---------- contrôles et outils ----------

    private int validerQuantite(int quantite) {
        if (quantite < 1 || quantite > QUANTITE_MAX) {
            throw new ValidationException("quantité",
                    "La quantité doit être comprise entre 1 et " + QUANTITE_MAX + ".");
        }
        return quantite;
    }

    // RG-04 : la quantité ne peut pas dépasser le stock disponible de l'offre
    private void verifierQuantite(Offre offre, int quantiteTotale) {
        if (quantiteTotale > QUANTITE_MAX) {
            throw new ValidationException("quantité",
                    "La quantité totale ne peut pas dépasser " + QUANTITE_MAX + ".");
        }
        if (quantiteTotale > offre.stockDisponible()) {
            throw new StockInsuffisantException("Stock insuffisant : seulement "
                    + offre.stockDisponible() + " unité(s) disponible(s).");
        }
    }

    private Offre offreActive(Connection conn, long offreId) throws SQLException {
        Offre offre = offreDao.trouverParId(conn, offreId)
                .orElseThrow(() -> new ValidationException("Offre introuvable."));
        if (!offre.isActif()) {
            throw new ValidationException("Cette offre n'est plus disponible à la vente.");
        }
        if (offre.isExpiree()) {
            throw new ValidationException("Ce produit a atteint sa date d'expiration : il n'est plus en vente.");
        }
        return offre;
    }

    // Un seul panier par utilisateur ; si deux requêtes le créent en même temps, la base refuse la seconde
    private Panier panierDe(Connection conn, Utilisateur acteur) throws SQLException {
        Optional<Panier> existant = panierDao.trouverParUtilisateur(conn, acteur.getId());
        if (existant.isPresent()) {
            return existant.get();
        }
        try {
            return panierDao.creer(conn, acteur.getId());
        } catch (SQLException e) {
            if (e.getErrorCode() == ERREUR_DOUBLON_MYSQL) {
                return panierDao.trouverParUtilisateur(conn, acteur.getId()).orElseThrow();
            }
            throw e;
        }
    }

    private Panier charger(Connection conn, Panier panier) throws SQLException {
        panier.setLignes(panierDao.trouverLignes(conn, panier.getId()));
        return panier;
    }
}