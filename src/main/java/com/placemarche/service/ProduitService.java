package com.placemarche.service;

import com.placemarche.dao.AttributProduitDao;
import com.placemarche.dao.CategorieDao;
import com.placemarche.dao.ProduitDao;
import com.placemarche.modele.AttributProduit;
import com.placemarche.modele.Produit;
import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ProduitService {

    private static final int NB_ATTRIBUTS_MAX = 20;

    private final ProduitDao produitDao;
    private final AttributProduitDao attributDao;
    private final CategorieDao categorieDao;

    public ProduitService(ProduitDao produitDao, AttributProduitDao attributDao, CategorieDao categorieDao) {
        this.produitDao = produitDao;
        this.attributDao = attributDao;
        this.categorieDao = categorieDao;
    }

    // EF-06 : fiche produit (nom, description, marque, catégorie, attributs). Prix et stock : voir Offre.
    public Produit creer(Utilisateur acteur, long categorieId, String nom, String description,
                         String marque, Map<String, String> attributs) {
        Autorisation.exigerRole(acteur, Role.VENDEUR, Role.ADMIN);
        String nomValide = Validation.texteObligatoire(nom, "nom", 200);
        String descriptionValide = Validation.texteFacultatif(description, "description", 5000);
        String marqueValide = Validation.texteFacultatif(marque, "marque", 100);
        Map<String, String> attributsValides = validerAttributs(attributs);

        return Transactions.executer(conn -> {
            categorieDao.trouverParId(conn, categorieId)
                    .orElseThrow(() -> new ValidationException("catégorie", "La catégorie est introuvable."));
            Produit produit = produitDao.creer(conn,
                    new Produit(categorieId, nomValide, descriptionValide, marqueValide));
            for (Map.Entry<String, String> attribut : attributsValides.entrySet()) {
                attributDao.creer(conn,
                        new AttributProduit(produit.getId(), attribut.getKey(), attribut.getValue()));
            }
            return produit;
        });
    }

    /**
     * Modifie la fiche d'un produit (nom, description, marque, catégorie, attributs).
     * Un vendeur ne peut le faire que s'il est le seul à vendre ce produit : la fiche est partagée entre vendeurs
     * (EF-07), la changer modifierait l'offre des autres. L'administrateur peut toujours la modifier.
     */
    public Produit modifier(Utilisateur acteur, long produitId, long categorieId, String nom, String description,
                            String marque, Map<String, String> attributs) {
        Autorisation.exigerRole(acteur, Role.VENDEUR, Role.ADMIN);
        String nomValide = Validation.texteObligatoire(nom, "nom", 200);
        String descriptionValide = Validation.texteFacultatif(description, "description", 5000);
        String marqueValide = Validation.texteFacultatif(marque, "marque", 100);
        Map<String, String> attributsValides = validerAttributs(attributs);

        return Transactions.executer(conn -> {
            produitDao.trouverParId(conn, produitId)
                    .orElseThrow(() -> new ValidationException("Produit introuvable."));
            exigerDroitSurFiche(conn, acteur, produitId);
            categorieDao.trouverParId(conn, categorieId)
                    .orElseThrow(() -> new ValidationException("catégorie", "La catégorie est introuvable."));
            produitDao.modifier(conn, produitId, categorieId, nomValide, descriptionValide, marqueValide);
            attributDao.supprimerParProduit(conn, produitId);
            for (Map.Entry<String, String> attribut : attributsValides.entrySet()) {
                attributDao.creer(conn, new AttributProduit(produitId, attribut.getKey(), attribut.getValue()));
            }
            return produitDao.trouverParId(conn, produitId).orElseThrow();
        });
    }

    /** Vrai si l'acteur a le droit de modifier la fiche (pour griser les champs dans l'écran). */
    public boolean peutModifierFiche(Utilisateur acteur, long produitId) {
        Autorisation.exigerRole(acteur, Role.VENDEUR, Role.ADMIN);
        return Transactions.executer(conn -> {
            try {
                exigerDroitSurFiche(conn, acteur, produitId);
                return true;
            } catch (com.placemarche.modele.AccesRefuseException e) {
                return false;
            }
        });
    }

    private void exigerDroitSurFiche(java.sql.Connection conn, Utilisateur acteur, long produitId)
            throws java.sql.SQLException {
        if (acteur.getRole() == Role.ADMIN) {
            return;
        }
        int[] offres = produitDao.compterOffres(conn, produitId, acteur.getId());
        if (offres[0] == 0) {
            throw new com.placemarche.modele.AccesRefuseException("Ce produit n'est pas dans votre boutique.");
        }
        if (offres[1] > 0) {
            throw new com.placemarche.modele.AccesRefuseException("Ce produit est aussi vendu par d'autres vendeurs : "
                    + "seule l'administration peut modifier sa fiche. Vous pouvez modifier votre offre (prix, stock).");
        }
    }

    // Lecture publique
    public Produit trouver(long id) {
        return Transactions.executer(conn -> produitDao.trouverParId(conn, id)
                .orElseThrow(() -> new ValidationException("Produit introuvable.")));
    }

    public List<AttributProduit> attributsDe(long produitId) {
        return Transactions.executer(conn -> attributDao.trouverParProduit(conn, produitId));
    }

    // Liste paginée (page à partir de 1, 50 lignes au maximum)
    public List<Produit> listerParCategorie(long categorieId, int page, int taille) {
        int limite = Validation.taillePage(taille);
        int decalage = Validation.decalage(page, taille);
        return Transactions.executer(conn -> produitDao.trouverParCategorie(conn, categorieId, limite, decalage));
    }

    // Les noms d'attributs sont mis en minuscules : « Couleur » et « couleur » forment une seule facette
    private Map<String, String> validerAttributs(Map<String, String> attributs) {
        Map<String, String> valides = new LinkedHashMap<>();
        if (attributs == null) {
            return valides;
        }
        if (attributs.size() > NB_ATTRIBUTS_MAX) {
            throw new ValidationException("attributs",
                    "Un produit accepte au maximum " + NB_ATTRIBUTS_MAX + " attributs.");
        }
        for (Map.Entry<String, String> attribut : attributs.entrySet()) {
            String nom = Validation.texteObligatoire(attribut.getKey(), "nom de l'attribut", 60).toLowerCase();
            String valeur = Validation.texteObligatoire(attribut.getValue(), "valeur de l'attribut", 100);
            valides.put(nom, valeur);
        }
        return valides;
    }
}
