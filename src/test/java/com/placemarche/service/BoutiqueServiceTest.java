package com.placemarche.service;

import com.placemarche.dao.BoutiqueDaoJdbc;
import com.placemarche.dao.UtilisateurDao;
import com.placemarche.dao.UtilisateurDaoJdbc;
import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.Role;
import com.placemarche.modele.StatutBoutique;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;
import com.placemarche.util.DatabaseUtil;
import com.placemarche.util.MotDePasseUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BoutiqueServiceTest {

    private final UtilisateurDao utilisateurDao = new UtilisateurDaoJdbc();
    private final UtilisateurService utilisateurService = new UtilisateurService(utilisateurDao);
    private final BoutiqueService boutiqueService = new BoutiqueService(new BoutiqueDaoJdbc(), utilisateurDao);

    private final List<Long> boutiques = new ArrayList<>();
    private final List<Long> produits = new ArrayList<>();
    private final List<Long> categories = new ArrayList<>();
    private final List<Long> utilisateurs = new ArrayList<>();

    @AfterEach
    void nettoyer() throws SQLException {
        try (Connection conn = DatabaseUtil.getConnection()) {
            supprimerTout(conn, "DELETE FROM mouvement_stock WHERE offre_id IN "
                    + "(SELECT id FROM offre WHERE boutique_id = ?)", boutiques);
            supprimerTout(conn, "DELETE FROM offre WHERE boutique_id = ?", boutiques);
            supprimerTout(conn, "DELETE FROM boutique WHERE id = ?", boutiques);
            supprimerTout(conn, "DELETE FROM produit WHERE id = ?", produits);
            supprimerTout(conn, "DELETE FROM categorie WHERE id = ?", categories);
            supprimerTout(conn, "DELETE FROM utilisateur WHERE id = ?", utilisateurs);
        }
    }

    @Test
    void rg01_une_boutique_en_attente_ne_peut_pas_publier() throws SQLException {
        Boutique boutique = nouvelleBoutique(nouveauClient());
        try (Connection conn = DatabaseUtil.getConnection()) {
            assertThrows(ValidationException.class,
                    () -> boutiqueService.verifierBoutiqueValidee(conn, boutique.getId()));
        }
    }

    @Test
    void rg01_une_boutique_validee_peut_publier() throws SQLException {
        Boutique boutique = nouvelleBoutique(nouveauClient());
        boutiqueService.valider(creerAdmin(), boutique.getId());
        try (Connection conn = DatabaseUtil.getConnection()) {
            assertDoesNotThrow(() -> boutiqueService.verifierBoutiqueValidee(conn, boutique.getId()));
        }
    }

    @Test
    void rg01_la_suspension_desactive_toutes_les_offres() throws SQLException {
        Utilisateur admin = creerAdmin();
        Boutique boutique = nouvelleBoutique(nouveauClient());
        boutiqueService.valider(admin, boutique.getId());
        long offreId = insererOffreActive(boutique.getId());
        assertTrue(offreEstActive(offreId));

        Boutique suspendue = boutiqueService.suspendre(admin, boutique.getId());

        assertEquals(StatutBoutique.SUSPENDUE, suspendue.getStatut());
        assertFalse(offreEstActive(offreId));
    }

    @Test
    void ef03_la_validation_fait_du_proprietaire_un_vendeur() throws SQLException {
        Utilisateur client = nouveauClient();
        Boutique boutique = nouvelleBoutique(client);
        boutiqueService.valider(creerAdmin(), boutique.getId());

        try (Connection conn = DatabaseUtil.getConnection()) {
            Utilisateur relu = utilisateurDao.trouverParId(conn, client.getId()).orElseThrow();
            assertEquals(Role.VENDEUR, relu.getRole());
        }
    }

    @Test
    void rg15_un_client_ne_peut_pas_valider_une_boutique() {
        Utilisateur client = nouveauClient();
        Boutique boutique = nouvelleBoutique(client);
        assertThrows(AccesRefuseException.class,
                () -> boutiqueService.valider(client, boutique.getId()));
    }

    @Test
    void ef02_un_nom_de_boutique_deja_pris_est_refuse() {
        Utilisateur client = nouveauClient();
        Boutique premiere = nouvelleBoutique(client);
        assertThrows(ValidationException.class,
                () -> boutiqueService.demanderOuverture(client, premiere.getNom(), "autre", "Wave 771234567"));
    }

    @Test
    void ef02_les_champs_obligatoires_sont_controles() {
        Utilisateur client = nouveauClient();
        ValidationException erreur = assertThrows(ValidationException.class,
                () -> boutiqueService.demanderOuverture(client, "  ", "desc", "Wave 771234567"));
        assertEquals("nom", erreur.getChamp());
        assertThrows(ValidationException.class,
                () -> boutiqueService.demanderOuverture(client, "Ma boutique", "desc", ""));
    }

    // ---------- outils de test ----------

    private Utilisateur nouveauClient() {
        Utilisateur u = utilisateurService.inscrire("Client test",
                "client-" + UUID.randomUUID() + "@test.sn", "motdepasse1", "771234567");
        utilisateurs.add(u.getId());
        return u;
    }

    private Utilisateur creerAdmin() throws SQLException {
        String sel = MotDePasseUtil.genererSel();
        Utilisateur admin = new Utilisateur("Admin test", "admin-" + UUID.randomUUID() + "@test.sn",
                MotDePasseUtil.hacher("motdepasse1", sel), sel, null, Role.ADMIN);
        try (Connection conn = DatabaseUtil.getConnection()) {
            admin = utilisateurDao.creer(conn, admin);
        }
        utilisateurs.add(admin.getId());
        return admin;
    }

    private Boutique nouvelleBoutique(Utilisateur proprietaire) {
        Boutique b = boutiqueService.demanderOuverture(proprietaire,
                "Boutique " + UUID.randomUUID(), "Description", "Wave 771234567");
        boutiques.add(b.getId());
        return b;
    }

    private long insererOffreActive(long boutiqueId) throws SQLException {
        try (Connection conn = DatabaseUtil.getConnection()) {
            long categorieId = inserer(conn, "INSERT INTO categorie (nom) VALUES (?)",
                    "Categorie test " + UUID.randomUUID());
            categories.add(categorieId);
            long produitId = inserer(conn, "INSERT INTO produit (categorie_id, nom) VALUES (?, ?)",
                    categorieId, "Produit test");
            produits.add(produitId);
            return inserer(conn,
                    "INSERT INTO offre (produit_id, boutique_id, prix, stock_physique) VALUES (?, ?, ?, ?)",
                    produitId, boutiqueId, new BigDecimal("1000.00"), 10);
        }
    }

    private boolean offreEstActive(long offreId) throws SQLException {
        try (Connection conn = DatabaseUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT actif FROM offre WHERE id = ?")) {
            ps.setLong(1, offreId);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                return rs.getBoolean(1);
            }
        }
    }

    private long inserer(Connection conn, String sql, Object... parametres) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < parametres.length; i++) {
                ps.setObject(i + 1, parametres[i]);
            }
            ps.executeUpdate();
            try (ResultSet cles = ps.getGeneratedKeys()) {
                cles.next();
                return cles.getLong(1);
            }
        }
    }

    private void supprimerTout(Connection conn, String sql, List<Long> ids) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (Long id : ids) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
        }
    }
}