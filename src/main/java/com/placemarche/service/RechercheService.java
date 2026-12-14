package com.placemarche.service;

import com.placemarche.dao.AttributProduitDao;
import com.placemarche.dao.CategorieDao;
import com.placemarche.dao.ProduitDao;
import com.placemarche.dao.RechercheDao;
import com.placemarche.modele.Categorie;
import com.placemarche.modele.CritereRecherche;
import com.placemarche.modele.FicheProduit;
import com.placemarche.modele.Produit;
import com.placemarche.modele.ProduitResume;
import com.placemarche.modele.ResultatRecherche;
import com.placemarche.modele.Tri;
import com.placemarche.modele.ValidationException;
import com.placemarche.util.CachesCatalogue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Module C : recherche plein texte à facettes (EF-09 à EF-12), accessible sans compte. */
public class RechercheService {

    private final RechercheDao rechercheDao;
    private final CategorieDao categorieDao;
    private final ProduitDao produitDao;
    private final AttributProduitDao attributDao;

    public RechercheService(RechercheDao rechercheDao, CategorieDao categorieDao, ProduitDao produitDao,
                            AttributProduitDao attributDao) {
        this.rechercheDao = rechercheDao;
        this.categorieDao = categorieDao;
        this.produitDao = produitDao;
        this.attributDao = attributDao;
    }

    public ResultatRecherche rechercher(CritereRecherche critere) {
        valider(critere);
        critere.setCategorieIds(descendants(critere.getCategorieId()));
        if (critere.getApresId() != null) {
            critere.tri(Tri.NOUVEAUTE);       // le curseur (keyset) suit l'ordre des identifiants
        }

        // Produits de la page demandée : toujours calculés (dépendent du tri et de la page)
        List<ProduitResume> produits = Transactions.executer(conn -> rechercheDao.rechercher(conn, critere));

        // Total et comptages de facettes : mis en cache (ils ne dépendent que des filtres)
        ResultatRecherche comptages = CachesCatalogue.FACETTES.obtenir(critere.cleFacettes(), () ->
                Transactions.executer(conn -> new ResultatRecherche(List.of(), rechercheDao.compter(conn, critere), 1,
                        critere.getTaille(), rechercheDao.facettes(conn, critere))));
        return new ResultatRecherche(produits, comptages.total(), critere.getPage(), critere.getTaille(),
                comptages.facettes());
    }

    /** Fiche produit avec ses offres, en cache. */
    public FicheProduit fiche(long produitId) {
        FicheProduit fiche = CachesCatalogue.FICHES.obtenir(produitId, () -> Transactions.executer(conn -> {
            Produit produit = produitDao.trouverParId(conn, produitId)
                    .orElseThrow(() -> new ValidationException("Produit introuvable."));
            String categorie = categorieDao.trouverParId(conn, produit.getCategorieId())
                    .map(Categorie::getNom).orElse("");
            double[] avis = rechercheDao.statistiquesAvis(conn, produitId);
            return new FicheProduit(produit, categorie, attributDao.trouverParProduit(conn, produitId),
                    rechercheDao.offresDuProduit(conn, produitId), avis[0], (int) avis[1]);
        }));
        return fiche;
    }

    /** Arbre des catégories (liste à plat avec parentId), en cache. */
    public List<Categorie> categories() {
        return CachesCatalogue.CATEGORIES.obtenir("toutes",
                () -> Collections.unmodifiableList(Transactions.executer(categorieDao::trouverToutes)));
    }

    private void valider(CritereRecherche c) {
        Validation.taillePage(c.getTaille());
        Validation.decalage(c.getPage(), c.getTaille());
        if (c.getTexte() != null && c.getTexte().length() > 100) {
            throw new ValidationException("recherche", "La recherche ne doit pas dépasser 100 caractères.");
        }
        BigDecimal min = c.getPrixMin();
        BigDecimal max = c.getPrixMax();
        if ((min != null && min.signum() < 0) || (max != null && max.signum() < 0)) {
            throw new ValidationException("prix", "Les prix ne peuvent pas être négatifs.");
        }
        if (min != null && max != null && min.compareTo(max) > 0) {
            throw new ValidationException("prix", "Le prix minimum dépasse le prix maximum.");
        }
        if (c.getNoteMin() != null && (c.getNoteMin() < 1 || c.getNoteMin() > 5)) {
            throw new ValidationException("note", "La note minimale doit être comprise entre 1 et 5.");
        }
        if (c.getMarques().size() > 20 || c.getBoutiqueNoms().size() > 20 || c.getAttributs().size() > 10) {
            throw new ValidationException("Trop de filtres sélectionnés.");
        }
        for (Map.Entry<String, java.util.Set<String>> e : c.getAttributs().entrySet()) {
            if (e.getValue().size() > 20) {
                throw new ValidationException("Trop de valeurs sélectionnées pour « " + e.getKey() + " ».");
            }
        }
    }

    // La catégorie choisie et toutes ses sous-catégories
    private List<Long> descendants(Long categorieId) {
        if (categorieId == null) {
            return new ArrayList<>();
        }
        List<Categorie> toutes = categories();
        List<Long> ids = new ArrayList<>();
        ids.add(categorieId);
        for (int i = 0; i < ids.size() && ids.size() < 500; i++) {
            long parent = ids.get(i);
            for (Categorie c : toutes) {
                if (c.getParentId() != null && c.getParentId() == parent && !ids.contains(c.getId())) {
                    ids.add(c.getId());
                }
            }
        }
        return ids;
    }
}
