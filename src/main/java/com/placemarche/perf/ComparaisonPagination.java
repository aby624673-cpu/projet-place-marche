package com.placemarche.perf;

import com.placemarche.modele.CritereRecherche;
import com.placemarche.modele.ProduitResume;
import com.placemarche.modele.Tri;
import com.placemarche.service.Services;
import com.placemarche.util.DatabaseUtil;

import java.util.List;

/**
 * Compare LIMIT/OFFSET et pagination par curseur (keyset) sur la liste des produits « nouveautés ».
 * Le coût de OFFSET augmente avec la profondeur ; le curseur reste constant.
 *
 *   mvn -q exec:java -Dexec.mainClass=com.placemarche.perf.ComparaisonPagination
 */
public final class ComparaisonPagination {

    private ComparaisonPagination() {
    }

    public static void main(String[] args) {
        Services services = new Services(new com.placemarche.service.PasserelleSimulee(),
                new com.placemarche.service.TransporteurSimule());
        int taille = 50;
        int[] profondeurs = {1, 10, 100, 400};
        System.out.printf("%-12s %14s %14s%n", "Page", "OFFSET (ms)", "Curseur (ms)");
        for (int page : profondeurs) {
            long t0 = System.nanoTime();
            services.recherche.rechercher(new CritereRecherche().tri(Tri.NOUVEAUTE).page(page).taille(taille));
            double offset = (System.nanoTime() - t0) / 1e6;

            // Pour comparer à armes égales : on obtient d'abord le curseur de la page précédente
            Long curseur = null;
            if (page > 1) {
                List<ProduitResume> precedente = services.recherche.rechercher(
                        new CritereRecherche().tri(Tri.NOUVEAUTE).page(page - 1).taille(taille)).produits();
                if (!precedente.isEmpty()) {
                    curseur = precedente.get(precedente.size() - 1).produitId();
                }
            }
            long t1 = System.nanoTime();
            services.recherche.rechercher(new CritereRecherche().tri(Tri.NOUVEAUTE).taille(taille).apresId(curseur));
            double keyset = (System.nanoTime() - t1) / 1e6;
            System.out.printf("%-12d %14.1f %14.1f%n", page, offset, keyset);
        }
        DatabaseUtil.fermer();
    }
}
