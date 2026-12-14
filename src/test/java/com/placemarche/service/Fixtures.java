package com.placemarche.service;

import com.placemarche.modele.Adresse;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.Categorie;
import com.placemarche.modele.Commande;
import com.placemarche.modele.EtatOffre;
import com.placemarche.modele.Offre;
import com.placemarche.modele.Produit;
import com.placemarche.modele.Utilisateur;
import com.placemarche.util.DatabaseUtil;
import com.placemarche.util.MotDePasseUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Year;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Jeu de données de test (intégration MySQL) : crée ce qu'il faut puis nettoie tout dans le bon ordre. */
final class Fixtures implements AutoCloseable {

    static final String MOT_DE_PASSE = "motdepasse1";

    record Vendeur(Utilisateur utilisateur, Boutique boutique) {
    }

    record Client(Utilisateur utilisateur, Adresse adresse) {
    }

    final PasserelleSimulee passerelle = new PasserelleSimulee();
    final Services s = new Services(passerelle, new TransporteurSimule());
    final Utilisateur admin;

    private final List<Long> utilisateurs = new ArrayList<>();
    private final List<Long> boutiques = new ArrayList<>();
    private final List<Long> produits = new ArrayList<>();
    private final List<Long> categories = new ArrayList<>();

    Fixtures() throws SQLException {
        String email = "admin-" + UUID.randomUUID() + "@test.sn";
        String sel = MotDePasseUtil.genererSel();
        long id;
        try (Connection conn = DatabaseUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement("INSERT INTO utilisateur (nom, email, mot_de_passe_hash, sel, "
                     + "role) VALUES ('Admin test', ?, ?, ?, 'ADMIN')", java.sql.Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, email);
            ps.setString(2, MotDePasseUtil.hacher(MOT_DE_PASSE, sel));
            ps.setString(3, sel);
            ps.executeUpdate();
            try (var cles = ps.getGeneratedKeys()) {
                cles.next();
                id = cles.getLong(1);
            }
        }
        utilisateurs.add(id);
        admin = s.utilisateurs.connecter(email, MOT_DE_PASSE);
    }

    Vendeur vendeur() {
        Utilisateur u = s.utilisateurs.inscrire("Vendeur test", "v-" + UUID.randomUUID() + "@test.sn", MOT_DE_PASSE, null);
        utilisateurs.add(u.getId());
        Boutique b = s.boutiques.demanderOuverture(u, "Boutique " + UUID.randomUUID(), "Boutique de test", "Wave 770000000");
        boutiques.add(b.getId());
        s.boutiques.valider(admin, b.getId());
        return new Vendeur(s.utilisateurs.recharger(u.getId()), b);
    }

    Client client() {
        Utilisateur u = s.utilisateurs.inscrire("Client test", "c-" + UUID.randomUUID() + "@test.sn", MOT_DE_PASSE, null);
        utilisateurs.add(u.getId());
        Adresse a = s.adresses.ajouter(u, "Domicile", "Rue 1", "Dakar", "Dakar", "Sénégal", "770000000", true);
        return new Client(u, a);
    }

    Categorie categorie() {
        Categorie c = s.categories.creer(admin, null, "Cat " + UUID.randomUUID(), null);
        categories.add(c.getId());
        return c;
    }

    Produit produit(Vendeur v, Categorie c, String nom, String marque, Map<String, String> attributs) {
        Produit p = s.produits.creer(v.utilisateur(), c.getId(), nom, "Produit de test " + nom, marque, attributs);
        produits.add(p.getId());
        return p;
    }

    Offre offre(Vendeur v, Produit p, int stock, String prix) {
        return s.offres.publier(v.utilisateur(), v.boutique().getId(), p.getId(), EtatOffre.NEUF, new BigDecimal(prix),
                stock, 2);
    }

    /** Une offre sur un produit neuf, avec sa catégorie : le plus court chemin vers quelque chose à acheter. */
    Offre nouvelleOffre(Vendeur v, int stock, String prix) {
        Produit p = produit(v, categorie(), "Article " + UUID.randomUUID(), null, Map.of());
        return offre(v, p, stock, prix);
    }

    /** Commande créée (EN_ATTENTE, stock réservé) à partir d'un panier d'une ligne par offre. */
    Commande commander(Client c, Offre... offres) {
        for (Offre o : offres) {
            s.paniers.ajouter(c.utilisateur(), o.getId(), 1);
        }
        return s.commandes.creerDepuisPanier(c.utilisateur(), c.adresse().getId());
    }

    PasserellePaiement.Carte carteValide() {
        return new PasserellePaiement.Carte(PasserelleSimulee.CARTE_ACCEPTEE, "Client test", 12,
                Year.now().getValue() + 2, "123");
    }

    int stockPhysique(long offreId) throws SQLException {
        return entier("SELECT stock_physique FROM offre WHERE id = ?", offreId);
    }

    int stockReserve(long offreId) throws SQLException {
        return entier("SELECT stock_reserve FROM offre WHERE id = ?", offreId);
    }

    void executer(String sql, Object... params) throws SQLException {
        try (Connection conn = DatabaseUtil.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            ps.executeUpdate();
        }
    }

    private int entier(String sql, long id) throws SQLException {
        try (Connection conn = DatabaseUtil.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (var rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    @Override
    public void close() throws SQLException {
        try (Connection conn = DatabaseUtil.getConnection()) {
            // Ordre imposé par les clés étrangères : avis, expéditions, paiements, commandes, puis le reste
            supprimer(conn, "DELETE FROM avis WHERE utilisateur_id = ?", utilisateurs);
            supprimer(conn, "DELETE FROM expedition WHERE sous_commande_id IN (SELECT sc.id FROM sous_commande sc "
                    + "JOIN commande c ON c.id = sc.commande_id WHERE c.client_id = ?)", utilisateurs);
            supprimer(conn, "DELETE FROM paiement WHERE commande_id IN (SELECT id FROM commande WHERE client_id = ?)",
                    utilisateurs);
            supprimer(conn, "DELETE FROM commande WHERE client_id = ?", utilisateurs);
            supprimer(conn, "DELETE FROM panier WHERE utilisateur_id = ?", utilisateurs);
            supprimer(conn, "DELETE FROM mouvement_stock WHERE offre_id IN (SELECT id FROM offre WHERE boutique_id = ?)",
                    boutiques);
            supprimer(conn, "DELETE FROM offre WHERE boutique_id = ?", boutiques);
            supprimer(conn, "DELETE FROM produit WHERE id = ?", produits);
            supprimer(conn, "DELETE FROM boutique WHERE id = ?", boutiques);
            List<Long> inversees = new ArrayList<>(categories);
            Collections.reverse(inversees);
            supprimer(conn, "DELETE FROM categorie WHERE id = ?", inversees);
            supprimer(conn, "DELETE FROM utilisateur WHERE id = ?", utilisateurs);
        }
    }

    private void supprimer(Connection conn, String sql, List<Long> ids) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (long id : ids) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
        }
    }
}
