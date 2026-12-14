package com.placemarche.service;

import com.placemarche.modele.Categorie;
import com.placemarche.modele.CritereRecherche;
import com.placemarche.modele.Offre;
import com.placemarche.modele.ProduitResume;
import com.placemarche.modele.ResultatRecherche;
import com.placemarche.modele.Tri;
import com.placemarche.modele.ValidationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Module C : EF-09 à EF-12 (nécessite MySQL avec l'index FULLTEXT du schéma). */
class RechercheServiceTest {

    private Fixtures f;
    private Fixtures.Vendeur vendeur;
    private Categorie categorie;
    private String mot;

    @BeforeEach
    void preparer() throws SQLException {
        f = new Fixtures();
        vendeur = f.vendeur();
        categorie = f.categorie();
        mot = "zq" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);     // mot unique à ce test
        f.offre(vendeur, f.produit(vendeur, categorie, mot + " lampe rouge", "Alpha", Map.of("couleur", "rouge")), 5, "3000");
        f.offre(vendeur, f.produit(vendeur, categorie, mot + " chaise rouge", "Alpha", Map.of("couleur", "rouge")), 5, "9000");
        f.offre(vendeur, f.produit(vendeur, categorie, mot + " table bleue", "Beta", Map.of("couleur", "bleu")), 0, "15000");
    }

    @AfterEach
    void nettoyer() throws SQLException {
        f.close();
    }

    private CritereRecherche critere() {
        return new CritereRecherche().texte(mot).categorie(categorie.getId());
    }

    @Test
    void ef09_la_recherche_plein_texte_trouve_les_produits() {
        assertEquals(3, f.s.recherche.rechercher(critere()).total());
        assertEquals(1, f.s.recherche.rechercher(new CritereRecherche().texte(mot + " table")).total());
    }

    @Test
    void ef11_chaque_facette_renvoie_ses_valeurs_et_leur_effectif() {
        ResultatRecherche r = f.s.recherche.rechercher(critere());
        assertEquals(2L, r.facettes().get("couleur").get("rouge"));
        assertEquals(1L, r.facettes().get("couleur").get("bleu"));
        assertEquals(2L, r.facettes().get("Marque").get("Alpha"));
        assertEquals(3L, r.facettes().get("Vendeur").get(vendeur.boutique().getNom()));
    }

    @Test
    void ef10_les_filtres_se_combinent() {
        assertEquals(2, f.s.recherche.rechercher(critere().attribut("couleur", "rouge")).total());
        assertEquals(1, f.s.recherche.rechercher(critere().attribut("couleur", "rouge").prixMin(new BigDecimal("5000"))).total());
        assertEquals(1, f.s.recherche.rechercher(critere().marque("Beta")).total());
        assertEquals(2, f.s.recherche.rechercher(critere().disponibleSeulement(true)).total());
        assertEquals(3, f.s.recherche.rechercher(critere().boutique(vendeur.boutique().getId())).total());
        assertEquals(3, f.s.recherche.rechercher(critere().boutiqueNom(vendeur.boutique().getNom())).total());
        assertEquals(0, f.s.recherche.rechercher(critere().prixMin(new BigDecimal("100000"))).total());
    }

    @Test
    void ef12_le_tri_et_la_pagination_sont_appliques() {
        List<ProduitResume> croissant = f.s.recherche.rechercher(critere().tri(Tri.PRIX_CROISSANT)).produits();
        assertEquals(new BigDecimal("3000.00"), croissant.get(0).prixMin());
        List<ProduitResume> decroissant = f.s.recherche.rechercher(critere().tri(Tri.PRIX_DECROISSANT)).produits();
        assertEquals(new BigDecimal("15000.00"), decroissant.get(0).prixMin());

        ResultatRecherche page1 = f.s.recherche.rechercher(critere().taille(2).tri(Tri.PRIX_CROISSANT));
        ResultatRecherche page2 = f.s.recherche.rechercher(critere().taille(2).page(2).tri(Tri.PRIX_CROISSANT));
        assertEquals(2, page1.produits().size());
        assertEquals(1, page2.produits().size());
        assertEquals(3, page1.total());
        assertEquals(2, page1.nombrePages());
    }

    @Test
    void ef12_la_pagination_par_curseur_donne_la_meme_suite_que_offset() {
        List<ProduitResume> offset = f.s.recherche.rechercher(critere().taille(2).tri(Tri.NOUVEAUTE)).produits();
        long curseur = offset.get(1).produitId();
        List<ProduitResume> suite = f.s.recherche.rechercher(critere().taille(2).apresId(curseur)).produits();
        assertEquals(1, suite.size());
        assertTrue(suite.get(0).produitId() < curseur);
    }

    @Test
    void la_taille_de_page_est_plafonnee_a_50() {
        assertThrows(ValidationException.class, () -> f.s.recherche.rechercher(critere().taille(51)));
        assertThrows(ValidationException.class, () -> f.s.recherche.rechercher(critere().page(0)));
    }

    @Test
    void les_saisies_hostiles_ne_cassent_pas_la_recherche() {
        for (String saisie : new String[]{"' OR '1'='1", "\"; DROP TABLE produit; --", "+++ ---", "%_\\", "(((", "*"}) {
            assertDoesNotThrow(() -> f.s.recherche.rechercher(new CritereRecherche().texte(saisie)));
        }
        assertThrows(ValidationException.class, () -> f.s.recherche.rechercher(new CritereRecherche().texte("a".repeat(101))));
    }

    @Test
    void les_offres_d_une_boutique_suspendue_disparaissent_du_catalogue() {
        f.s.boutiques.suspendre(f.admin, vendeur.boutique().getId());
        assertEquals(0, f.s.recherche.rechercher(critere()).total());       // RG-01
    }

    @Test
    void la_fiche_produit_liste_les_offres_de_plusieurs_vendeurs() {
        var autre = f.vendeur();
        ProduitResume p = f.s.recherche.rechercher(critere().marque("Beta")).produits().get(0);
        Offre concurrente = f.s.offres.publier(autre.utilisateur(), autre.boutique().getId(), p.produitId(),
                com.placemarche.modele.EtatOffre.NEUF, new BigDecimal("14000"), 3, 1);          // EF-07
        var fiche = f.s.recherche.fiche(p.produitId());
        assertEquals(2, fiche.offres().size());
        assertEquals(concurrente.getId(), fiche.offres().get(0).offreId());       // la moins chère en premier
    }
}
