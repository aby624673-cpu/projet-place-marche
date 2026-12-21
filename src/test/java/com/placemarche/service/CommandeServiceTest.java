package com.placemarche.service;

import com.placemarche.dao.AdresseDaoJdbc;
import com.placemarche.dao.AttributProduitDaoJdbc;
import com.placemarche.dao.BoutiqueDaoJdbc;
import com.placemarche.dao.CategorieDaoJdbc;
import com.placemarche.dao.CommandeDaoJdbc;
import com.placemarche.dao.CommissionDaoJdbc;
import com.placemarche.dao.LigneCommandeDaoJdbc;
import com.placemarche.dao.MouvementStockDaoJdbc;
import com.placemarche.dao.OffreDaoJdbc;
import com.placemarche.dao.PanierDaoJdbc;
import com.placemarche.dao.ProduitDaoJdbc;
import com.placemarche.dao.SousCommandeDaoJdbc;
import com.placemarche.dao.UtilisateurDao;
import com.placemarche.dao.UtilisateurDaoJdbc;
import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.Adresse;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.Categorie;
import com.placemarche.modele.Commande;
import com.placemarche.modele.EtatOffre;
import com.placemarche.modele.LigneCommande;
import com.placemarche.modele.MouvementStock;
import com.placemarche.modele.Offre;
import com.placemarche.modele.Produit;
import com.placemarche.modele.Role;
import com.placemarche.modele.SousCommande;
import com.placemarche.modele.StatutCommande;
import com.placemarche.modele.StatutSousCommande;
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
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class CommandeServiceTest {

    private static final String MOT_DE_PASSE = "motdepasse1";

    private final UtilisateurDao utilisateurDao = new UtilisateurDaoJdbc();
    private final BoutiqueDaoJdbc boutiqueDao = new BoutiqueDaoJdbc();
    private final CategorieDaoJdbc categorieDao = new CategorieDaoJdbc();
    private final ProduitDaoJdbc produitDao = new ProduitDaoJdbc();
    private final OffreDaoJdbc offreDao = new OffreDaoJdbc();
    private final PanierDaoJdbc panierDao = new PanierDaoJdbc();

    private final UtilisateurService utilisateurService = new UtilisateurService(utilisateurDao);
    private final BoutiqueService boutiqueService = new BoutiqueService(boutiqueDao, utilisateurDao);
    private final CategorieService categorieService = new CategorieService(categorieDao);
    private final ProduitService produitService =
            new ProduitService(produitDao, new AttributProduitDaoJdbc(), categorieDao);
    private final OffreService offreService = new OffreService(offreDao, boutiqueDao, produitDao);
    private final StockService stockService =
            new StockService(offreDao, boutiqueDao, new MouvementStockDaoJdbc());
    private final PanierService panierService = new PanierService(panierDao, offreDao);
    private final AdresseService adresseService = new AdresseService(new AdresseDaoJdbc());
    private final CommissionService commissionService = new CommissionService(new CommissionDaoJdbc());
    private final CommandeService commandeService = new CommandeService(new CommandeDaoJdbc(),
            new SousCommandeDaoJdbc(), new LigneCommandeDaoJdbc(), panierDao, new AdresseDaoJdbc(),
            offreDao, boutiqueDao, stockService, commissionService);

    private final List<Long> utilisateurs = new ArrayList<>();
    private final List<Long> boutiques = new ArrayList<>();
    private final List<Long> produits = new ArrayList<>();
    private final List<Long> categories = new ArrayList<>();

    private Utilisateur admin;

    private record Vendeur(Utilisateur utilisateur, Boutique boutique) {
    }

    private record Client(Utilisateur utilisateur, Adresse adresse) {
    }

    @BeforeEach
    void preparer() throws SQLException {
        admin = creerAdmin();
    }

    @AfterEach
    void nettoyer() throws SQLException {
        try (Connection conn = DatabaseUtil.getConnection()) {
            // La commande emporte ses sous-commandes et ses lignes (ON DELETE CASCADE)
            supprimer(conn, "DELETE FROM commande WHERE client_id = ?", utilisateurs);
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

    // ---------- EF-17 + RG-09 : une commande découpée par vendeur ----------

    @Test
    void ef17_une_commande_multi_vendeurs_est_decoupee_en_sous_commandes() {
        Vendeur v1 = nouveauVendeur();
        Vendeur v2 = nouveauVendeur();
        Offre a1 = nouvelleOffre(v1, 10, "1000");
        Offre a2 = nouvelleOffre(v1, 10, "500");
        Offre b = nouvelleOffre(v2, 10, "2000");
        Client client = nouveauClient();
        panierService.ajouter(client.utilisateur(), a1.getId(), 2);
        panierService.ajouter(client.utilisateur(), a2.getId(), 1);
        panierService.ajouter(client.utilisateur(), b.getId(), 1);

        Commande commande = commandeService.creerDepuisPanier(client.utilisateur(), client.adresse().getId());

        assertEquals(StatutCommande.EN_ATTENTE, commande.getStatut());
        assertEquals(2, commande.getSousCommandes().size());
        assertMontant("4500", commande.getTotal());
        SousCommande sc1 = sousCommandeDe(commande, v1.boutique().getId());
        assertEquals(2, sc1.getLignes().size());
        assertMontant("2500", sc1.getSousTotal());
        assertMontant("250", sc1.getTotalCommission());       // 10 % par défaut (RG-08)
        assertMontant("2250", sc1.getMontantNet());           // RG-09
        SousCommande sc2 = sousCommandeDe(commande, v2.boutique().getId());
        assertMontant("2000", sc2.getSousTotal());
        assertMontant("200", sc2.getTotalCommission());
        assertMontant("1800", sc2.getMontantNet());

        // Le panier est vidé et le stock réservé
        assertTrue(panierService.consulter(client.utilisateur()).getLignes().isEmpty());
        assertEquals(2, relire(a1.getId()).getStockReserve());
        assertEquals(1, relire(a2.getId()).getStockReserve());
        assertEquals(1, relire(b.getId()).getStockReserve());

        // La relecture donne les mêmes données, avec une expiration à venir (RG-06)
        Commande relue = commandeService.detail(client.utilisateur(), commande.getId());
        assertEquals(2, relue.getSousCommandes().size());
        assertEquals(3, relue.getSousCommandes().stream().mapToInt(sc -> sc.getLignes().size()).sum());
        assertTrue(relue.getDateExpiration().isAfter(relue.getDateCreation()));
    }

    // ---------- RG-05 : prix figé ----------

    @Test
    void rg05_le_prix_est_fige_dans_la_ligne_de_commande() {
        Vendeur v = nouveauVendeur();
        Offre offre = nouvelleOffre(v, 10, "1000");
        Client client = nouveauClient();
        panierService.ajouter(client.utilisateur(), offre.getId(), 2);
        Commande commande = commandeService.creerDepuisPanier(client.utilisateur(), client.adresse().getId());

        offreService.modifierPrix(v.utilisateur(), offre.getId(), new BigDecimal("1500"));

        Commande relue = commandeService.detail(client.utilisateur(), commande.getId());
        LigneCommande ligne = relue.getSousCommandes().get(0).getLignes().get(0);
        assertMontant("1000", ligne.getPrixUnitaire());
        assertMontant("2000", relue.getTotal());
        assertMontant("1500", relire(offre.getId()).getPrix());     // l'offre, elle, a bien changé
    }

    // ---------- RG-07 : la dernière unité ne va qu'à un seul client ----------

    @Test
    void rg07_la_derniere_unite_ne_va_qu_a_un_seul_client() throws Exception {
        Offre offre = nouvelleOffre(nouveauVendeur(), 1, "1000");
        List<Client> clients = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            Client c = nouveauClient();
            panierService.ajouter(c.utilisateur(), offre.getId(), 1);    // accepté : rien n'est encore réservé
            clients.add(c);
        }

        List<String> resultats = commanderEnParallele(clients);

        assertEquals(1, Collections.frequency(resultats, "OK"), "Un seul client doit obtenir l'unité : " + resultats);
        assertEquals(19, Collections.frequency(resultats, "STOCK"), "Les autres doivent recevoir un refus de stock");
        Offre finale = relire(offre.getId());
        assertEquals(1, finale.getStockReserve());
        assertEquals(1, finale.getStockPhysique());
        assertEquals(0, finale.stockDisponible());                       // jamais de stock négatif
        int commandes = 0;
        for (Client c : clients) {
            commandes += commandeService.mesCommandes(c.utilisateur(), 1, 50).size();
        }
        assertEquals(1, commandes);
    }

    @Test
    void rg07_pas_d_interblocage_quand_deux_clients_commandent_les_memes_offres_dans_un_ordre_different() throws Exception {
        Vendeur v = nouveauVendeur();
        Offre o1 = nouvelleOffre(v, 1, "1000");
        Offre o2 = nouvelleOffre(v, 1, "2000");
        Client a = nouveauClient();
        Client b = nouveauClient();
        panierService.ajouter(a.utilisateur(), o1.getId(), 1);
        panierService.ajouter(a.utilisateur(), o2.getId(), 1);
        panierService.ajouter(b.utilisateur(), o2.getId(), 1);           // ordre inverse
        panierService.ajouter(b.utilisateur(), o1.getId(), 1);

        List<String> resultats = commanderEnParallele(List.of(a, b));

        assertEquals(1, Collections.frequency(resultats, "OK"), resultats.toString());
        assertEquals(1, Collections.frequency(resultats, "STOCK"), resultats.toString());
        assertEquals(1, relire(o1.getId()).getStockReserve());
        assertEquals(1, relire(o2.getId()).getStockReserve());
    }

    // ---------- RG-03 : un échec annule toute la commande ----------

    @Test
    void rg03_un_stock_insuffisant_annule_toute_la_commande() {
        Vendeur v = nouveauVendeur();
        Offre o1 = nouvelleOffre(v, 5, "1000");                          // créée en premier : identifiant plus petit
        Offre o2 = nouvelleOffre(v, 1, "2000");
        Client b = nouveauClient();
        Client a = nouveauClient();
        panierService.ajouter(b.utilisateur(), o1.getId(), 2);
        panierService.ajouter(b.utilisateur(), o2.getId(), 1);
        panierService.ajouter(a.utilisateur(), o2.getId(), 1);
        commandeService.creerDepuisPanier(a.utilisateur(), a.adresse().getId());   // A prend la dernière unité de o2

        assertThrows(StockInsuffisantException.class,
                () -> commandeService.creerDepuisPanier(b.utilisateur(), b.adresse().getId()));

        assertEquals(0, relire(o1.getId()).getStockReserve(), "La réservation de o1 doit être annulée (rollback)");
        assertEquals(2, panierService.consulter(b.utilisateur()).getLignes().size(), "Le panier doit être conservé");
        assertTrue(commandeService.mesCommandes(b.utilisateur(), 1, 50).isEmpty());
    }

    // ---------- RG-06 : expiration après 15 minutes ----------

    @Test
    void rg06_une_commande_non_payee_expire_et_son_stock_est_libere() throws SQLException {
        Vendeur v = nouveauVendeur();
        Offre offre = nouvelleOffre(v, 10, "1000");
        Client client = nouveauClient();
        panierService.ajouter(client.utilisateur(), offre.getId(), 4);
        Commande commande = commandeService.creerDepuisPanier(client.utilisateur(), client.adresse().getId());
        assertEquals(4, relire(offre.getId()).getStockReserve());

        // On simule le passage du temps : l'expiration est repoussée dans le passé
        sql("UPDATE commande SET date_expiration = ? WHERE id = ?",
                Timestamp.valueOf(LocalDateTime.now().minusHours(1)), commande.getId());
        int expirees = commandeService.expirerCommandesNonPayees();

        assertTrue(expirees >= 1);
        Commande relue = commandeService.detail(client.utilisateur(), commande.getId());
        assertEquals(StatutCommande.EXPIREE, relue.getStatut());
        assertEquals(StatutSousCommande.ANNULEE, relue.getSousCommandes().get(0).getStatut());
        Offre apres = relire(offre.getId());
        assertEquals(0, apres.getStockReserve());
        assertEquals(10, apres.getStockPhysique());
        List<MouvementStock> historique = stockService.historique(v.utilisateur(), offre.getId(), 1, 50);
        assertTrue(historique.stream().anyMatch(m -> m.getType() == TypeMouvement.RESERVATION));
        assertTrue(historique.stream().anyMatch(m -> m.getType() == TypeMouvement.LIBERATION));
    }

    @Test
    void rg06_une_commande_encore_dans_son_delai_reste_en_attente() {
        Offre offre = nouvelleOffre(nouveauVendeur(), 10, "1000");
        Client client = nouveauClient();
        panierService.ajouter(client.utilisateur(), offre.getId(), 2);
        Commande commande = commandeService.creerDepuisPanier(client.utilisateur(), client.adresse().getId());

        commandeService.expirerCommandesNonPayees();

        assertEquals(StatutCommande.EN_ATTENTE,
                commandeService.detail(client.utilisateur(), commande.getId()).getStatut());
        assertEquals(2, relire(offre.getId()).getStockReserve());
    }

    // ---------- EF-19 + RG-11 : annulation ----------

    @Test
    void ef19_l_annulation_d_une_commande_non_payee_libere_le_stock() {
        Offre offre = nouvelleOffre(nouveauVendeur(), 10, "1000");
        Client client = nouveauClient();
        Client autre = nouveauClient();
        panierService.ajouter(client.utilisateur(), offre.getId(), 3);
        Commande commande = commandeService.creerDepuisPanier(client.utilisateur(), client.adresse().getId());

        assertThrows(AccesRefuseException.class, () -> commandeService.annuler(autre.utilisateur(), commande.getId()));
        Commande annulee = commandeService.annuler(client.utilisateur(), commande.getId());

        assertEquals(StatutCommande.ANNULEE, annulee.getStatut());
        assertEquals(StatutSousCommande.ANNULEE, annulee.getSousCommandes().get(0).getStatut());
        assertEquals(0, relire(offre.getId()).getStockReserve());
        assertThrows(ValidationException.class, () -> commandeService.annuler(client.utilisateur(), commande.getId()));
    }

    @Test
    void rg11_une_commande_avec_une_sous_commande_expediee_ne_peut_pas_etre_annulee() throws SQLException {
        Offre offre = nouvelleOffre(nouveauVendeur(), 10, "1000");
        Client client = nouveauClient();
        panierService.ajouter(client.utilisateur(), offre.getId(), 3);
        Commande commande = commandeService.creerDepuisPanier(client.utilisateur(), client.adresse().getId());
        sql("UPDATE sous_commande SET statut = 'EXPEDIEE' WHERE commande_id = ?", commande.getId());

        assertThrows(ValidationException.class, () -> commandeService.annuler(client.utilisateur(), commande.getId()));

        assertEquals(StatutCommande.EN_ATTENTE,
                commandeService.detail(client.utilisateur(), commande.getId()).getStatut());
        assertEquals(3, relire(offre.getId()).getStockReserve());         // le stock n'a pas bougé
    }

    // ---------- RG-08 : priorité des taux de commission ----------

    @Test
    void rg08_le_taux_vendeur_prime_sur_le_taux_categorie_qui_prime_sur_le_taux_par_defaut() throws SQLException {
        Vendeur v = nouveauVendeur();
        Offre offre = nouvelleOffre(v, 10, "1000");
        long categorieId = produitService.trouver(offre.getProduitId()).getCategorieId();

        assertMontant("0.10", taux(offre.getId()));                       // défaut de la plateforme
        sql("UPDATE categorie SET taux_commission = ? WHERE id = ?", new BigDecimal("0.12"), categorieId);
        assertMontant("0.12", taux(offre.getId()));                       // catégorie
        sql("UPDATE boutique SET taux_commission = ? WHERE id = ?", new BigDecimal("0.08"), v.boutique().getId());
        assertMontant("0.08", taux(offre.getId()));                       // vendeur
    }

    // ---------- EF-18 + RG-15 : historique et isolation ----------

    @Test
    void ef18_chacun_ne_voit_que_ses_propres_commandes_et_sous_commandes() {
        Vendeur v1 = nouveauVendeur();
        Vendeur v2 = nouveauVendeur();
        Offre offre = nouvelleOffre(v1, 10, "1000");
        Client c1 = nouveauClient();
        Client c2 = nouveauClient();
        panierService.ajouter(c1.utilisateur(), offre.getId(), 1);
        panierService.ajouter(c2.utilisateur(), offre.getId(), 2);
        Commande commande1 = commandeService.creerDepuisPanier(c1.utilisateur(), c1.adresse().getId());
        commandeService.creerDepuisPanier(c2.utilisateur(), c2.adresse().getId());

        assertEquals(1, commandeService.mesCommandes(c1.utilisateur(), 1, 50).size());
        assertThrows(AccesRefuseException.class, () -> commandeService.detail(c2.utilisateur(), commande1.getId()));

        List<SousCommande> duVendeur = commandeService.sousCommandesDeLaBoutique(
                v1.utilisateur(), v1.boutique().getId(), 1, 50);
        assertEquals(2, duVendeur.size());
        assertTrue(duVendeur.stream().allMatch(sc -> sc.getLignes().size() == 1));
        assertThrows(AccesRefuseException.class, () -> commandeService.sousCommandesDeLaBoutique(
                v2.utilisateur(), v1.boutique().getId(), 1, 50));
        assertThrows(AccesRefuseException.class, () -> commandeService.sousCommandesDeLaBoutique(
                c1.utilisateur(), v1.boutique().getId(), 1, 50));
    }

    // ---------- contrôles de saisie ----------

    @Test
    void controles_de_saisie_de_la_commande() {
        Offre offre = nouvelleOffre(nouveauVendeur(), 10, "1000");
        Client client = nouveauClient();
        Client autre = nouveauClient();
        Utilisateur u = client.utilisateur();

        assertThrows(ValidationException.class, () -> commandeService.creerDepuisPanier(u, client.adresse().getId()));   // panier vide

        panierService.ajouter(u, offre.getId(), 2);
        ValidationException adresseEtrangere = assertThrows(ValidationException.class,
                () -> commandeService.creerDepuisPanier(u, autre.adresse().getId()));
        assertEquals("adresse", adresseEtrangere.getChamp());
        assertThrows(ValidationException.class, () -> commandeService.creerDepuisPanier(u, 999_999_999L));
        assertEquals(1, panierService.consulter(u).getLignes().size());                                               // panier conservé
        assertEquals(0, relire(offre.getId()).getStockReserve());

        assertThrows(AccesRefuseException.class, () -> commandeService.creerDepuisPanier(admin, 1L));
        assertThrows(ValidationException.class, () -> commandeService.mesCommandes(u, 0, 10));
        assertThrows(ValidationException.class, () -> commandeService.mesCommandes(u, 1, 51));
    }

    // ---------- outils de test ----------

    // Lance toutes les commandes en même temps (le signal de départ est donné quand tous les fils sont prêts)
    private List<String> commanderEnParallele(List<Client> clients) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(clients.size());
        CountDownLatch depart = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();
        for (Client c : clients) {
            futures.add(pool.submit(() -> {
                depart.await();
                try {
                    commandeService.creerDepuisPanier(c.utilisateur(), c.adresse().getId());
                    return "OK";
                } catch (StockInsuffisantException e) {
                    return "STOCK";
                } catch (RuntimeException e) {
                    return "ERREUR : " + e;
                }
            }));
        }
        depart.countDown();
        List<String> resultats = new ArrayList<>();
        for (Future<String> futur : futures) {
            resultats.add(futur.get(60, TimeUnit.SECONDS));
        }
        pool.shutdown();
        return resultats;
    }

    private void assertMontant(String attendu, BigDecimal reel) {
        assertEquals(0, new BigDecimal(attendu).compareTo(reel), "Attendu " + attendu + " mais trouvé " + reel);
    }

    private SousCommande sousCommandeDe(Commande commande, long boutiqueId) {
        return commande.getSousCommandes().stream()
                .filter(sc -> sc.getBoutiqueId() == boutiqueId)
                .findFirst()
                .orElseThrow();
    }

    private BigDecimal taux(long offreId) {
        return Transactions.executer(conn -> commissionService.tauxApplicable(conn, offreId));
    }

    private Offre relire(long offreId) {
        return Transactions.executer(conn -> offreDao.trouverParId(conn, offreId).orElseThrow());
    }

    private void sql(String requete, Object... parametres) throws SQLException {
        try (Connection conn = DatabaseUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(requete)) {
            for (int i = 0; i < parametres.length; i++) {
                ps.setObject(i + 1, parametres[i]);
            }
            ps.executeUpdate();
        }
    }

    private Client nouveauClient() {
        Utilisateur u = utilisateurService.inscrire("Client test",
                "client-" + UUID.randomUUID() + "@test.sn", MOT_DE_PASSE, "771234567");
        utilisateurs.add(u.getId());
        Adresse adresse = adresseService.ajouter(u, "Maison", "Rue 1", "Dakar", null, "Sénégal", null, true);
        return new Client(u, adresse);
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

    private Offre nouvelleOffre(Vendeur v, int stock, String prix) {
        Categorie categorie = categorieService.creer(admin, null, "Categorie " + UUID.randomUUID(), null);
        categories.add(categorie.getId());
        Produit produit = produitService.creer(v.utilisateur(), categorie.getId(), "Produit test",
                "Description", "Marque", Map.of("couleur", "rouge"));
        produits.add(produit.getId());
        return offreService.publier(v.utilisateur(), v.boutique().getId(), produit.getId(),
                EtatOffre.NEUF, new BigDecimal(prix), stock, 1);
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