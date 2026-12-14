package com.placemarche.service;

import com.placemarche.dao.AttributProduitDaoJdbc;
import com.placemarche.dao.BoutiqueDaoJdbc;
import com.placemarche.dao.CategorieDaoJdbc;
import com.placemarche.dao.OffreDaoJdbc;
import com.placemarche.dao.ProduitDaoJdbc;
import com.placemarche.dao.UtilisateurDao;
import com.placemarche.dao.UtilisateurDaoJdbc;
import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.Categorie;
import com.placemarche.modele.EtatOffre;
import com.placemarche.modele.Offre;
import com.placemarche.modele.Produit;
import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;
import com.placemarche.util.DatabaseUtil;
import com.placemarche.util.MotDePasseUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CatalogueServiceTest {

    private static final String MOT_DE_PASSE = "motdepasse1";

    private final UtilisateurDao utilisateurDao = new UtilisateurDaoJdbc();
    private final BoutiqueDaoJdbc boutiqueDao = new BoutiqueDaoJdbc();
    private final CategorieDaoJdbc categorieDao = new CategorieDaoJdbc();
    private final ProduitDaoJdbc produitDao = new ProduitDaoJdbc();

    private final UtilisateurService utilisateurService = new UtilisateurService(utilisateurDao);
    private final BoutiqueService boutiqueService = new BoutiqueService(boutiqueDao, utilisateurDao);
    private final CategorieService categorieService = new CategorieService(categorieDao);
    private final ProduitService produitService =
            new ProduitService(produitDao, new AttributProduitDaoJdbc(), categorieDao);
    private final OffreService offreService =
            new OffreService(new OffreDaoJdbc(), boutiqueDao, produitDao);

    private final List<Long> utilisateurs = new ArrayList<>();
    private final List<Long> boutiques = new ArrayList<>();
    private final List<Long> produits = new ArrayList<>();
    private final List<Long> categories = new ArrayList<>();

    private Utilisateur admin;

    private record Vendeur(Utilisateur utilisateur, Boutique boutique) {
    }

    @BeforeEach
    void preparer() throws SQLException {
        admin = creerAdmin();
    }

    @AfterEach
    void nettoyer() throws SQLException {
        try (Connection conn = DatabaseUtil.getConnection()) {
                        supprimer(conn, "DELETE FROM mouvement_stock WHERE offre_id IN "
                    + "(SELECT id FROM offre WHERE boutique_id = ?)", boutiques);
            supprimer(conn, "DELETE FROM offre WHERE boutique_id = ?", boutiques);
            supprimer(conn, "DELETE FROM produit WHERE id = ?", produits);
            supprimer(conn, "DELETE FROM boutique WHERE id = ?", boutiques);
            List<Long> categoriesInversees = new ArrayList<>(categories);
            Collections.reverse(categoriesInversees);                       // les enfants avant les parents
            supprimer(conn, "DELETE FROM categorie WHERE id = ?", categoriesInversees);
            supprimer(conn, "DELETE FROM utilisateur WHERE id = ?", utilisateurs);
        }
    }

    // ---------- EF-05 : catégories ----------

    @Test
    void ef05_un_client_ne_peut_pas_creer_une_categorie() {
        Utilisateur client = nouveauClient();
        assertThrows(AccesRefuseException.class,
                () -> categorieService.creer(client, null, "Interdit", null));
    }

    @Test
    void ef05_le_taux_de_commission_doit_etre_entre_0_et_100_pourcent() {
        assertThrows(ValidationException.class,
                () -> categorieService.creer(admin, null, "Trop haut", new BigDecimal("1.5")));
        assertThrows(ValidationException.class,
                () -> categorieService.creer(admin, null, "Negatif", new BigDecimal("-0.1")));
        Categorie valide = categorieService.creer(admin, null, "Categorie " + UUID.randomUUID(),
                new BigDecimal("0.08"));
        categories.add(valide.getId());
        assertEquals(0, new BigDecimal("0.08").compareTo(valide.getTauxCommission()));
    }

    @Test
    void ef05_une_sous_categorie_garde_son_parent() {
        Categorie parent = nouvelleCategorie(null);
        Categorie enfant = nouvelleCategorie(parent.getId());
        assertEquals(parent.getId(), enfant.getParentId());
        assertTrue(categorieService.enfants(parent.getId()).stream()
                .anyMatch(c -> c.getId() == enfant.getId()));
    }

    // ---------- RG-01 : boutique validée ----------

    @Test
    void rg01_une_boutique_non_validee_ne_peut_pas_publier() throws SQLException {
        // Boutique créée mais jamais validée : le propriétaire reste CLIENT, donc on le passe VENDEUR en base
        String email = "attente-" + UUID.randomUUID() + "@test.sn";
        Utilisateur client = utilisateurService.inscrire("Vendeur en attente", email, MOT_DE_PASSE, null);
        utilisateurs.add(client.getId());
        Boutique boutique = boutiqueService.demanderOuverture(client, "Boutique " + UUID.randomUUID(), null,
                "Wave 771234567");
        boutiques.add(boutique.getId());
        try (Connection conn = DatabaseUtil.getConnection()) {
            utilisateurDao.changerRole(conn, client.getId(), Role.VENDEUR);
        }
        Utilisateur vendeur = utilisateurService.connecter(email, MOT_DE_PASSE);
        Produit produit = nouveauProduit(admin);

        assertThrows(ValidationException.class, () -> offreService.publier(vendeur, boutique.getId(),
                produit.getId(), EtatOffre.NEUF, new BigDecimal("1000"), 5, 2));
    }

    @Test
    void rg01_une_boutique_suspendue_ne_peut_pas_reactiver_une_offre() {
        Vendeur vendeur = nouveauVendeur();
        Produit produit = nouveauProduit(vendeur.utilisateur());
        Offre offre = offreService.publier(vendeur.utilisateur(), vendeur.boutique().getId(),
                produit.getId(), EtatOffre.NEUF, new BigDecimal("1000"), 5, 2);

        boutiqueService.suspendre(admin, vendeur.boutique().getId());   // désactive aussi l'offre

        assertThrows(ValidationException.class,
                () -> offreService.activer(vendeur.utilisateur(), offre.getId()));
    }

    // ---------- RG-02 : une offre par produit et par état ----------

    @Test
    void rg02_une_seule_offre_par_produit_et_par_etat() {
        Vendeur vendeur = nouveauVendeur();
        Produit produit = nouveauProduit(vendeur.utilisateur());
        offreService.publier(vendeur.utilisateur(), vendeur.boutique().getId(), produit.getId(),
                EtatOffre.NEUF, new BigDecimal("1000"), 5, 2);

        assertThrows(ValidationException.class, () -> offreService.publier(vendeur.utilisateur(),
                vendeur.boutique().getId(), produit.getId(), EtatOffre.NEUF, new BigDecimal("900"), 3, 1));
    }

    @Test
    void rg02_le_meme_produit_en_neuf_et_en_occasion_est_accepte() {
        Vendeur vendeur = nouveauVendeur();
        Produit produit = nouveauProduit(vendeur.utilisateur());
        offreService.publier(vendeur.utilisateur(), vendeur.boutique().getId(), produit.getId(),
                EtatOffre.NEUF, new BigDecimal("1000"), 5, 2);

        assertDoesNotThrow(() -> offreService.publier(vendeur.utilisateur(), vendeur.boutique().getId(),
                produit.getId(), EtatOffre.OCCASION, new BigDecimal("600"), 1, 1));
    }

    // ---------- EF-07 : un produit, plusieurs vendeurs ----------

    @Test
    void ef07_deux_vendeurs_peuvent_vendre_le_meme_produit() {
        Vendeur premier = nouveauVendeur();
        Vendeur second = nouveauVendeur();
        Produit produit = nouveauProduit(premier.utilisateur());
        offreService.publier(premier.utilisateur(), premier.boutique().getId(), produit.getId(),
                EtatOffre.NEUF, new BigDecimal("1000"), 5, 2);
        offreService.publier(second.utilisateur(), second.boutique().getId(), produit.getId(),
                EtatOffre.NEUF, new BigDecimal("900"), 8, 2);

        List<Offre> offres = offreService.offresDuProduit(produit.getId());
        assertEquals(2, offres.size());
        assertEquals(0, new BigDecimal("900.00").compareTo(offres.get(0).getPrix()));   // triées par prix
    }

    // ---------- EF-08 ----------

    @Test
    void ef08_un_vendeur_peut_desactiver_puis_reactiver_son_offre() {
        Vendeur vendeur = nouveauVendeur();
        Produit produit = nouveauProduit(vendeur.utilisateur());
        Offre offre = offreService.publier(vendeur.utilisateur(), vendeur.boutique().getId(),
                produit.getId(), EtatOffre.NEUF, new BigDecimal("1000"), 5, 2);
        assertTrue(offre.isActif());

        assertFalse(offreService.desactiver(vendeur.utilisateur(), offre.getId()).isActif());
        assertTrue(offreService.activer(vendeur.utilisateur(), offre.getId()).isActif());
    }

    // ---------- RG-15 : isolation des vendeurs ----------

    @Test
    void rg15_un_vendeur_ne_peut_pas_modifier_l_offre_d_un_autre() {
        Vendeur proprietaire = nouveauVendeur();
        Vendeur intrus = nouveauVendeur();
        Produit produit = nouveauProduit(proprietaire.utilisateur());
        Offre offre = offreService.publier(proprietaire.utilisateur(), proprietaire.boutique().getId(),
                produit.getId(), EtatOffre.NEUF, new BigDecimal("1000"), 5, 2);

        assertThrows(AccesRefuseException.class,
                () -> offreService.modifierPrix(intrus.utilisateur(), offre.getId(), new BigDecimal("1")));
        assertThrows(AccesRefuseException.class,
                () -> offreService.desactiver(intrus.utilisateur(), offre.getId()));
        assertThrows(AccesRefuseException.class, () -> offreService.publier(intrus.utilisateur(),
                proprietaire.boutique().getId(), produit.getId(), EtatOffre.OCCASION,
                new BigDecimal("500"), 1, 1));
    }

    // ---------- contrôles de saisie ----------

    @Test
    void controles_de_saisie_de_l_offre() {
        Vendeur vendeur = nouveauVendeur();
        Produit produit = nouveauProduit(vendeur.utilisateur());
        Utilisateur u = vendeur.utilisateur();
        long boutiqueId = vendeur.boutique().getId();

        ValidationException prixNul = assertThrows(ValidationException.class, () -> offreService.publier(
                u, boutiqueId, produit.getId(), EtatOffre.NEUF, BigDecimal.ZERO, 5, 2));
        assertEquals("prix", prixNul.getChamp());
        assertThrows(ValidationException.class, () -> offreService.publier(
                u, boutiqueId, produit.getId(), EtatOffre.NEUF, new BigDecimal("12.345"), 5, 2));
        assertThrows(ValidationException.class, () -> offreService.publier(
                u, boutiqueId, produit.getId(), EtatOffre.NEUF, null, 5, 2));
        ValidationException stockNegatif = assertThrows(ValidationException.class, () -> offreService.publier(
                u, boutiqueId, produit.getId(), EtatOffre.NEUF, new BigDecimal("1000"), -1, 2));
        assertEquals("stock", stockNegatif.getChamp());
        assertThrows(ValidationException.class, () -> offreService.publier(
                u, boutiqueId, produit.getId(), EtatOffre.NEUF, new BigDecimal("1000"), 5, -1));
        assertThrows(ValidationException.class, () -> offreService.publier(
                u, boutiqueId, produit.getId(), null, new BigDecimal("1000"), 5, 2));
    }

    // ---------- outils de test ----------

    private Utilisateur nouveauClient() {
        Utilisateur u = utilisateurService.inscrire("Client test",
                "client-" + UUID.randomUUID() + "@test.sn", MOT_DE_PASSE, "771234567");
        utilisateurs.add(u.getId());
        return u;
    }

    private Utilisateur creerAdmin() throws SQLException {
        String sel = MotDePasseUtil.genererSel();
        Utilisateur nouveau = new Utilisateur("Admin test", "admin-" + UUID.randomUUID() + "@test.sn",
                MotDePasseUtil.hacher(MOT_DE_PASSE, sel), sel, null, Role.ADMIN);
        try (Connection conn = DatabaseUtil.getConnection()) {
            nouveau = utilisateurDao.creer(conn, nouveau);
        }
        utilisateurs.add(nouveau.getId());
        return nouveau;
    }

    // Une boutique validée par l'administrateur. On se reconnecte pour relire le rôle VENDEUR en base.
    private Vendeur nouveauVendeur() {
        String email = "vendeur-" + UUID.randomUUID() + "@test.sn";
        Utilisateur client = utilisateurService.inscrire("Vendeur test", email, MOT_DE_PASSE, "771234567");
        utilisateurs.add(client.getId());
        Boutique boutique = boutiqueService.demanderOuverture(client, "Boutique " + UUID.randomUUID(),
                "Description", "Wave 771234567");
        boutiques.add(boutique.getId());
        boutiqueService.valider(admin, boutique.getId());
        Utilisateur vendeur = utilisateurService.connecter(email, MOT_DE_PASSE);
        return new Vendeur(vendeur, boutique);
    }

    private Categorie nouvelleCategorie(Long parentId) {
        Categorie c = categorieService.creer(admin, parentId, "Categorie " + UUID.randomUUID(), null);
        categories.add(c.getId());
        return c;
    }

    private Produit nouveauProduit(Utilisateur acteur) {
        Categorie categorie = nouvelleCategorie(null);
        Produit p = produitService.creer(acteur, categorie.getId(), "Produit test", "Description", "Marque",
                Map.of("couleur", "rouge"));
        produits.add(p.getId());
        return p;
    }

    private void supprimer(Connection conn, String sql, List<Long> ids) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (Long id : ids) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
        }
    }
}
