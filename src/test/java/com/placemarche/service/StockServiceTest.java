package com.placemarche.service;

import com.placemarche.dao.AttributProduitDaoJdbc;
import com.placemarche.dao.BoutiqueDaoJdbc;
import com.placemarche.dao.CategorieDaoJdbc;
import com.placemarche.dao.MouvementStockDaoJdbc;
import com.placemarche.dao.OffreDaoJdbc;
import com.placemarche.dao.ProduitDaoJdbc;
import com.placemarche.dao.UtilisateurDao;
import com.placemarche.dao.UtilisateurDaoJdbc;
import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.Categorie;
import com.placemarche.modele.EtatOffre;
import com.placemarche.modele.MouvementStock;
import com.placemarche.modele.Offre;
import com.placemarche.modele.Produit;
import com.placemarche.modele.Role;
import com.placemarche.modele.StockInsuffisantException;
import com.placemarche.modele.TypeMouvement;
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

class StockServiceTest {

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
            Collections.reverse(categoriesInversees);
            supprimer(conn, "DELETE FROM categorie WHERE id = ?", categoriesInversees);
            supprimer(conn, "DELETE FROM utilisateur WHERE id = ?", utilisateurs);
        }
    }

    // ---------- RG-03 : stock disponible = physique - réservé, jamais négatif ----------

    @Test
    void rg03_le_stock_disponible_est_physique_moins_reserve() {
        Vendeur v = nouveauVendeur();
        Offre offre = nouvelleOffre(v, 10, 5);
        reserver(offre.getId(), 4);

        Offre relue = relire(offre.getId());
        assertEquals(10, relue.getStockPhysique());
        assertEquals(4, relue.getStockReserve());
        assertEquals(6, relue.stockDisponible());
    }

    @Test
    void rg03_on_ne_peut_pas_reserver_plus_que_le_disponible() {
        Vendeur v = nouveauVendeur();
        Offre offre = nouvelleOffre(v, 5, 2);

        assertThrows(StockInsuffisantException.class, () -> reserver(offre.getId(), 6));
        assertEquals(0, relire(offre.getId()).getStockReserve());
    }

    @Test
    void rg03_une_sortie_ne_peut_pas_depasser_le_disponible() {
        Vendeur v = nouveauVendeur();
        Offre offre = nouvelleOffre(v, 5, 1);
        reserver(offre.getId(), 3);                       // disponible : 2

        assertThrows(StockInsuffisantException.class,
                () -> stockService.sortie(v.utilisateur(), offre.getId(), 3, null));
        assertEquals(3, stockService.sortie(v.utilisateur(), offre.getId(), 2, null).getStockPhysique());
    }

    @Test
    void rg03_le_stock_physique_ne_peut_pas_passer_sous_le_stock_reserve() {
        Vendeur v = nouveauVendeur();
        Offre offre = nouvelleOffre(v, 5, 1);
        reserver(offre.getId(), 3);

        ValidationException erreur = assertThrows(ValidationException.class,
                () -> stockService.ajusterA(v.utilisateur(), offre.getId(), 2, "inventaire"));
        assertEquals("stock", erreur.getChamp());
        assertEquals(5, relire(offre.getId()).getStockPhysique());
    }

    @Test
    void rg03_une_offre_desactivee_ne_peut_pas_etre_reservee() {
        Vendeur v = nouveauVendeur();
        Offre offre = nouvelleOffre(v, 5, 1);
        offreService.desactiver(v.utilisateur(), offre.getId());

        assertThrows(ValidationException.class, () -> reserver(offre.getId(), 1));
    }

    // ---------- EF-13 : chaque mouvement est historisé ----------

    @Test
    void ef13_chaque_mouvement_est_historise() {
        Vendeur v = nouveauVendeur();
        Offre offre = nouvelleOffre(v, 10, 2);                                  // ENTREE (stock initial)
        stockService.entree(v.utilisateur(), offre.getId(), 5, "livraison");    // 15
        stockService.sortie(v.utilisateur(), offre.getId(), 3, "casse");        // 12
        Offre finale = stockService.ajusterA(v.utilisateur(), offre.getId(), 20, "inventaire");

        assertEquals(20, finale.getStockPhysique());
        List<MouvementStock> historique = stockService.historique(v.utilisateur(), offre.getId(), 1, 50);
        assertEquals(4, historique.size());
        assertEquals(TypeMouvement.AJUSTEMENT, historique.get(0).getType());    // le plus récent d'abord
        assertEquals(8, historique.get(0).getQuantite());                        // écart : 20 - 12
        assertEquals(TypeMouvement.ENTREE, historique.get(3).getType());
    }

    // ---------- EF-14 : réservé à la commande, décrémenté au paiement ----------

    @Test
    void ef14_la_reservation_puis_le_paiement_decrementent_definitivement() {
        Vendeur v = nouveauVendeur();
        Offre offre = nouvelleOffre(v, 10, 2);
        reserver(offre.getId(), 4);
        executer(conn -> stockService.sortir(conn, offre.getId(), 4, null, "paiement"));

        Offre relue = relire(offre.getId());
        assertEquals(6, relue.getStockPhysique());
        assertEquals(0, relue.getStockReserve());
        List<MouvementStock> historique = stockService.historique(v.utilisateur(), offre.getId(), 1, 50);
        assertTrue(historique.stream().anyMatch(m -> m.getType() == TypeMouvement.RESERVATION));
        assertTrue(historique.stream().anyMatch(m -> m.getType() == TypeMouvement.SORTIE));
    }

    @Test
    void ef14_la_liberation_rend_le_stock_reserve() {
        Vendeur v = nouveauVendeur();
        Offre offre = nouvelleOffre(v, 10, 2);
        reserver(offre.getId(), 4);
        executer(conn -> stockService.liberer(conn, offre.getId(), 4, null, "expiration"));

        Offre relue = relire(offre.getId());
        assertEquals(10, relue.getStockPhysique());
        assertEquals(0, relue.getStockReserve());
        assertEquals(10, relue.stockDisponible());
    }

    // ---------- EF-15 : alerte sous le seuil ----------

    @Test
    void ef15_une_offre_sous_le_seuil_apparait_dans_les_alertes() {
        Vendeur v = nouveauVendeur();
        Offre offre = nouvelleOffre(v, 10, 5);
        assertTrue(stockService.offresSousSeuil(v.utilisateur(), v.boutique().getId()).isEmpty());

        stockService.sortie(v.utilisateur(), offre.getId(), 6, "vente en boutique");   // disponible : 4 < 5

        List<Offre> alertes = stockService.offresSousSeuil(v.utilisateur(), v.boutique().getId());
        assertEquals(1, alertes.size());
        assertEquals(offre.getId(), alertes.get(0).getId());
    }

    // ---------- RG-15 : isolation des vendeurs ----------

    @Test
    void rg15_un_vendeur_ne_peut_pas_toucher_au_stock_d_un_autre() {
        Vendeur proprietaire = nouveauVendeur();
        Vendeur intrus = nouveauVendeur();
        Offre offre = nouvelleOffre(proprietaire, 10, 2);
        Utilisateur u = intrus.utilisateur();

        assertThrows(AccesRefuseException.class, () -> stockService.entree(u, offre.getId(), 5, null));
        assertThrows(AccesRefuseException.class, () -> stockService.sortie(u, offre.getId(), 1, null));
        assertThrows(AccesRefuseException.class, () -> stockService.ajusterA(u, offre.getId(), 3, null));
        assertThrows(AccesRefuseException.class, () -> stockService.historique(u, offre.getId(), 1, 50));
        assertThrows(AccesRefuseException.class,
                () -> stockService.offresSousSeuil(u, proprietaire.boutique().getId()));
    }

    // ---------- contrôles de saisie ----------

    @Test
    void controles_de_saisie_du_stock() {
        Vendeur v = nouveauVendeur();
        Offre offre = nouvelleOffre(v, 10, 2);
        Utilisateur u = v.utilisateur();

        ValidationException quantiteNulle = assertThrows(ValidationException.class,
                () -> stockService.entree(u, offre.getId(), 0, null));
        assertEquals("quantité", quantiteNulle.getChamp());
        assertThrows(ValidationException.class, () -> stockService.entree(u, offre.getId(), -3, null));
        assertThrows(ValidationException.class, () -> stockService.entree(u, offre.getId(), 1_000_001, null));
        assertThrows(ValidationException.class, () -> stockService.sortie(u, offre.getId(), 0, null));
        ValidationException stockNegatif = assertThrows(ValidationException.class,
                () -> stockService.ajusterA(u, offre.getId(), -1, null));
        assertEquals("stock", stockNegatif.getChamp());
        assertThrows(ValidationException.class, () -> stockService.ajusterA(u, offre.getId(), 10, null));
    }

    // ---------- outils de test ----------

    private interface Travail {
        void executer(Connection conn) throws SQLException;
    }

    private void executer(Travail travail) {
        Transactions.executer(conn -> {
            travail.executer(conn);
            return null;
        });
    }

    private void reserver(long offreId, int quantite) {
        executer(conn -> stockService.reserver(conn, offreId, quantite, null, "test"));
    }

    private Offre relire(long offreId) {
        return Transactions.executer(conn -> offreDao.trouverParId(conn, offreId).orElseThrow());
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

    private Offre nouvelleOffre(Vendeur v, int stock, int seuil) {
        Categorie categorie = categorieService.creer(admin, null, "Categorie " + UUID.randomUUID(), null);
        categories.add(categorie.getId());
        Produit produit = produitService.creer(v.utilisateur(), categorie.getId(), "Produit test",
                "Description", "Marque", Map.of("couleur", "rouge"));
        produits.add(produit.getId());
        return offreService.publier(v.utilisateur(), v.boutique().getId(), produit.getId(),
                EtatOffre.NEUF, new BigDecimal("1000"), stock, seuil);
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
