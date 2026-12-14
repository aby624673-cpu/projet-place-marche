package com.placemarche.service;

import com.placemarche.dao.AttributProduitDaoJdbc;
import com.placemarche.dao.BoutiqueDaoJdbc;
import com.placemarche.dao.CategorieDaoJdbc;
import com.placemarche.dao.MouvementStockDaoJdbc;
import com.placemarche.dao.OffreDaoJdbc;
import com.placemarche.dao.PanierDaoJdbc;
import com.placemarche.dao.ProduitDaoJdbc;
import com.placemarche.dao.UtilisateurDao;
import com.placemarche.dao.UtilisateurDaoJdbc;
import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.Categorie;
import com.placemarche.modele.EtatOffre;
import com.placemarche.modele.Offre;
import com.placemarche.modele.Panier;
import com.placemarche.modele.Produit;
import com.placemarche.modele.Role;
import com.placemarche.modele.StockInsuffisantException;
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

class PanierServiceTest {

    private static final String MOT_DE_PASSE = "motdepasse1";

    private final UtilisateurDao utilisateurDao = new UtilisateurDaoJdbc();
    private final BoutiqueDaoJdbc boutiqueDao = new BoutiqueDaoJdbc();
    private final CategorieDaoJdbc categorieDao = new CategorieDaoJdbc();
    private final ProduitDaoJdbc produitDao = new ProduitDaoJdbc();
    private final OffreDaoJdbc offreDao = new OffreDaoJdbc();

    private final UtilisateurService utilisateurService = new UtilisateurService(utilisateurDao);
    private final BoutiqueService boutiqueService = new BoutiqueService(boutiqueDao, utilisateurDao);
    private final CategorieService categorieService = new CategorieService(categorieDao);
    private final ProduitService produitService =
            new ProduitService(produitDao, new AttributProduitDaoJdbc(), categorieDao);
    private final OffreService offreService = new OffreService(offreDao, boutiqueDao, produitDao);
    private final StockService stockService =
            new StockService(offreDao, boutiqueDao, new MouvementStockDaoJdbc());
    private final PanierService panierService = new PanierService(new PanierDaoJdbc(), offreDao);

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
            // Le panier supprimé emporte ses lignes (ON DELETE CASCADE)
            supprimer(conn, "DELETE FROM panier WHERE utilisateur_id = ?", utilisateurs);
            supprimer(conn, "DELETE FROM mouvement_stock WHERE offre_id IN "
                    + "(SELECT id FROM offre WHERE boutique_id = ?)", boutiques);
            supprimer(conn, "DELETE FROM offre WHERE boutique_id = ?", boutiques);
            supprimer(conn, "DELETE FROM produit WHERE id = ?", produits);
            supprimer(conn, "DELETE FROM boutique WHERE id = ?", boutiques);
            List<Long> categoriesInversees = new ArrayList<>(categories);
            Collections.reverse(categoriesInversees);
            supprimer(conn, "DELETE FROM categorie WHERE id = ?", categoriesInversees);
            supprimer(conn, "DELETE FROM utilisateur WHERE id = ?", utilisateurs);
        }
    }

    // ---------- RG-04 : la quantité ne dépasse pas le stock disponible ----------

    @Test
    void rg04_une_quantite_superieure_au_stock_disponible_est_refusee() {
        Offre offre = nouvelleOffre(nouveauVendeur(), 5, new BigDecimal("1000"));
        Utilisateur client = nouveauClient();

        assertThrows(StockInsuffisantException.class, () -> panierService.ajouter(client, offre.getId(), 6));
        assertTrue(panierService.consulter(client).getLignes().isEmpty());
        assertEquals(5, panierService.ajouter(client, offre.getId(), 5).getLignes().get(0).getQuantite());
    }

    @Test
    void rg04_les_ajouts_successifs_sont_cumules_et_limites_au_stock() {
        Offre offre = nouvelleOffre(nouveauVendeur(), 5, new BigDecimal("1000"));
        Utilisateur client = nouveauClient();

        panierService.ajouter(client, offre.getId(), 3);
        assertThrows(StockInsuffisantException.class, () -> panierService.ajouter(client, offre.getId(), 3));

        Panier panier = panierService.consulter(client);
        assertEquals(1, panier.getLignes().size());
        assertEquals(3, panier.getLignes().get(0).getQuantite());      // le refus n'a rien modifié

        assertEquals(5, panierService.ajouter(client, offre.getId(), 2).getLignes().get(0).getQuantite());
    }

    @Test
    void rg04_le_stock_deja_reserve_par_une_commande_est_deduit() {
        Offre offre = nouvelleOffre(nouveauVendeur(), 5, new BigDecimal("1000"));
        Utilisateur client = nouveauClient();
        Transactions.executer(conn -> {
            stockService.reserver(conn, offre.getId(), 3, null, "commande d'un autre client");
            return null;
        });                                                              // disponible : 2

        assertThrows(StockInsuffisantException.class, () -> panierService.ajouter(client, offre.getId(), 3));
        assertEquals(2, panierService.ajouter(client, offre.getId(), 2).getLignes().get(0).getQuantite());
    }

    // ---------- EF-16 ----------

    @Test
    void ef16_ajouter_modifier_et_retirer_une_offre() {
        Offre offre = nouvelleOffre(nouveauVendeur(), 5, new BigDecimal("1000"));
        Utilisateur client = nouveauClient();

        assertEquals(2, panierService.ajouter(client, offre.getId(), 2).getLignes().get(0).getQuantite());
        assertEquals(4, panierService.modifierQuantite(client, offre.getId(), 4).getLignes().get(0).getQuantite());
        assertThrows(StockInsuffisantException.class,
                () -> panierService.modifierQuantite(client, offre.getId(), 6));
        assertEquals(4, panierService.consulter(client).getLignes().get(0).getQuantite());

        assertTrue(panierService.retirer(client, offre.getId()).getLignes().isEmpty());
    }

    @Test
    void ef16_le_panier_contient_des_offres_de_plusieurs_vendeurs_et_calcule_le_total() {
        Offre offre1 = nouvelleOffre(nouveauVendeur(), 10, new BigDecimal("1000"));
        Offre offre2 = nouvelleOffre(nouveauVendeur(), 10, new BigDecimal("2500.50"));
        Utilisateur client = nouveauClient();

        panierService.ajouter(client, offre1.getId(), 2);
        Panier panier = panierService.ajouter(client, offre2.getId(), 1);

        assertEquals(2, panier.getLignes().size());
        assertNotEquals(panier.getLignes().get(0).getOffre().getBoutiqueId(),
                panier.getLignes().get(1).getOffre().getBoutiqueId());     // deux vendeurs différents
        assertEquals(0, new BigDecimal("4500.50").compareTo(panier.total()));
    }

    @Test
    void ef16_une_offre_desactivee_ne_peut_pas_etre_ajoutee() {
        Vendeur vendeur = nouveauVendeur();
        Offre offre = nouvelleOffre(vendeur, 5, new BigDecimal("1000"));
        offreService.desactiver(vendeur.utilisateur(), offre.getId());
        Utilisateur client = nouveauClient();

        assertThrows(ValidationException.class, () -> panierService.ajouter(client, offre.getId(), 1));
    }

    @Test
    void ef16_vider_le_panier() {
        Offre offre1 = nouvelleOffre(nouveauVendeur(), 5, new BigDecimal("1000"));
        Offre offre2 = nouvelleOffre(nouveauVendeur(), 5, new BigDecimal("2000"));
        Utilisateur client = nouveauClient();
        panierService.ajouter(client, offre1.getId(), 1);
        panierService.ajouter(client, offre2.getId(), 1);

        assertTrue(panierService.vider(client).getLignes().isEmpty());
        assertEquals(0, BigDecimal.ZERO.compareTo(panierService.consulter(client).total()));
    }

    // ---------- RG-15 : chaque utilisateur a son propre panier ----------

    @Test
    void rg15_chaque_utilisateur_a_son_propre_panier_et_l_admin_n_en_a_pas() {
        Offre offre = nouvelleOffre(nouveauVendeur(), 5, new BigDecimal("1000"));
        Utilisateur premier = nouveauClient();
        Utilisateur second = nouveauClient();

        panierService.ajouter(premier, offre.getId(), 2);

        assertEquals(1, panierService.consulter(premier).getLignes().size());
        assertTrue(panierService.consulter(second).getLignes().isEmpty());
        assertThrows(AccesRefuseException.class, () -> panierService.consulter(admin));
        assertThrows(AccesRefuseException.class, () -> panierService.ajouter(admin, offre.getId(), 1));
    }

    // ---------- contrôles de saisie ----------

    @Test
    void controles_de_saisie_du_panier() {
        Offre offre = nouvelleOffre(nouveauVendeur(), 5, new BigDecimal("1000"));
        Utilisateur client = nouveauClient();

        ValidationException quantiteNulle = assertThrows(ValidationException.class,
                () -> panierService.ajouter(client, offre.getId(), 0));
        assertEquals("quantité", quantiteNulle.getChamp());
        assertThrows(ValidationException.class, () -> panierService.ajouter(client, offre.getId(), -2));
        assertThrows(ValidationException.class, () -> panierService.ajouter(client, offre.getId(), 1000));
        assertThrows(ValidationException.class, () -> panierService.ajouter(client, 999_999_999L, 1));
        assertThrows(ValidationException.class, () -> panierService.retirer(client, offre.getId()));
        assertThrows(ValidationException.class, () -> panierService.modifierQuantite(client, offre.getId(), 2));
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

    private Offre nouvelleOffre(Vendeur v, int stock, BigDecimal prix) {
        Categorie categorie = categorieService.creer(admin, null, "Categorie " + UUID.randomUUID(), null);
        categories.add(categorie.getId());
        Produit produit = produitService.creer(v.utilisateur(), categorie.getId(), "Produit test",
                "Description", "Marque", Map.of("couleur", "rouge"));
        produits.add(produit.getId());
        return offreService.publier(v.utilisateur(), v.boutique().getId(), produit.getId(),
                EtatOffre.NEUF, prix, stock, 1);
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