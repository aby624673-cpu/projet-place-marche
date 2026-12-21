package com.placemarche.util;

import com.placemarche.modele.Categorie;
import com.placemarche.modele.FicheProduit;
import com.placemarche.modele.ResultatRecherche;

import java.util.List;

/**
 * Caches du catalogue (arbre des catégories, fiches produit, comptages de facettes).
 *
 * Stratégie d'invalidation :
 *  - durée de vie courte (TTL) pour tout : le pire retard est de quelques secondes ;
 *  - invalidation explicite après COMMIT dès qu'une transaction a modifié la structure du catalogue
 *    (offre créée, prix, activation, catégorie, produit, statut de boutique) : les DAO d'écriture appellent
 *    marquerModification() et Transactions vide les caches après le commit ;
 *  - les mouvements de stock (réservation, sortie) ne vident pas les caches : le stock est revérifié
 *    sous verrou à chaque commande, donc un affichage légèrement en retard est sans risque.
 */
public final class CachesCatalogue {

    private static final boolean ACTIF = DatabaseUtil.proprieteBool("cache.actif", true);
    private static final long TTL_MS = DatabaseUtil.proprieteEntier("cache.ttl.ms", 30_000);

    public static final CacheTtl<String, List<Categorie>> CATEGORIES = new CacheTtl<>(TTL_MS * 2, 8, ACTIF);
    public static final CacheTtl<Long, FicheProduit> FICHES = new CacheTtl<>(TTL_MS, 5_000, ACTIF);
    public static final CacheTtl<String, ResultatRecherche> FACETTES = new CacheTtl<>(TTL_MS, 2_000, ACTIF);

    private static final ThreadLocal<Boolean> MODIFIE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private CachesCatalogue() {
    }

    public static void marquerModification() {
        MODIFIE.set(Boolean.TRUE);
    }

    public static void reinitialiserMarque() {
        MODIFIE.set(Boolean.FALSE);
    }

    public static void invaliderSiModifie() {
        if (MODIFIE.get()) {
            invaliderTout();
        }
        MODIFIE.set(Boolean.FALSE);
    }

    public static void invaliderTout() {
        CATEGORIES.invaliderTout();
        FICHES.invaliderTout();
        FACETTES.invaliderTout();
    }

    public static void activer(boolean actif) {
        CATEGORIES.activer(actif);
        FICHES.activer(actif);
        FACETTES.activer(actif);
    }
}
