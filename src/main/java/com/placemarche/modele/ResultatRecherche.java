package com.placemarche.modele;

import java.util.List;
import java.util.Map;

/** Résultat d'une recherche : page de produits, total, et pour chaque facette ses valeurs avec leur effectif (EF-11). */
public record ResultatRecherche(List<ProduitResume> produits, long total, int page, int taille,
                                Map<String, Map<String, Long>> facettes) {

    public int nombrePages() {
        return (int) Math.max(1, (total + taille - 1) / taille);
    }
}
