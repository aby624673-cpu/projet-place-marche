package com.placemarche.perf;

import com.placemarche.util.DatabaseUtil;
import com.placemarche.util.MotDePasseUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Programme de peuplement (J4) : exécute des insertions JDBC groupées (addBatch / executeBatch).
 * Par défaut : 50 vendeurs, 20 000 produits, 50 000 offres, 10 000 commandes.
 *
 *   mvn -q exec:java -Dexec.mainClass=com.placemarche.perf.Peuplement [-Dexec.args="--produits 20000 ..."]
 *
 * Les comptes générés : perf.client{n}@perf.test et perf.vendeur{n}@perf.test, mot de passe « Perf2026x ».
 * Les identifiants sont calculés à partir des MAX(id) existants : le jeu de démonstration de data.sql est conservé.
 */
public final class Peuplement {

    static final String MOT_DE_PASSE = "Perf2026x";
    private static final int TAILLE_LOT = 1000;
    private static final String[] MOTS = {"robuste", "élégant", "léger", "compact", "premium", "classique", "moderne",
            "artisanal", "durable", "pratique", "confort", "solide", "familial", "professionnel", "portable",
            "traditionnel", "naturel", "brillant", "ergonomique", "polyvalent"};
    private static final String[] TYPES = {"casserole", "marmite", "assiette", "bol", "plateau", "vase", "lampe",
            "tapis", "coussin", "boubou", "sandale", "chemise", "sac", "perceuse", "marteau", "tournevis", "scie",
            "panier", "couverture", "théière", "bouteille", "tabouret", "étagère", "miroir", "rideau"};
    private static final String[] MARQUES = {"Tefal", "Bosch", "Stanley", "Artisanat local", "Cuir du Sahel",
            "Baobab Style", "Teranga", "Sahel Design", "Dakar Craft", "Jolof", "Lac Rose", "Gorée"};
    private static final String[] COULEURS = {"rouge", "bleu", "vert", "jaune", "noir", "blanc", "orange", "marron"};
    private static final String[] TAILLES = {"S", "M", "L", "XL", "38", "40", "42"};
    private static final String[] MATIERES = {"coton", "cuir", "bois", "inox", "acier", "terre cuite", "plastique"};

    private final int nbVendeurs;
    private final int nbClients;
    private final int nbProduits;
    private final int nbOffres;
    private final int nbCommandes;
    private final Random hasard = new Random(2026);

    Peuplement(int vendeurs, int clients, int produits, int offres, int commandes) {
        this.nbVendeurs = vendeurs;
        this.nbClients = clients;
        this.nbProduits = produits;
        this.nbOffres = offres;
        this.nbCommandes = commandes;
    }

    public static void main(String[] args) throws Exception {
        int vendeurs = option(args, "--vendeurs", 50);
        int clients = option(args, "--clients", 500);
        int produits = option(args, "--produits", 20_000);
        int offres = option(args, "--offres", 50_000);
        int commandes = option(args, "--commandes", 10_000);
        long debut = System.nanoTime();
        try (Connection conn = DatabaseUtil.getConnection()) {
            new Peuplement(vendeurs, clients, produits, offres, commandes).executer(conn);
        } finally {
            DatabaseUtil.fermer();
        }
        System.out.printf("Peuplement terminé en %.1f s%n", (System.nanoTime() - debut) / 1e9);
    }

    static int option(String[] args, String nom, int defaut) {
        for (int i = 0; i < args.length - 1; i++) {
            if (nom.equals(args[i])) {
                return Integer.parseInt(args[i + 1]);
            }
        }
        return defaut;
    }

    private void executer(Connection conn) throws SQLException {
        conn.setAutoCommit(false);
        long u0 = maxId(conn, "utilisateur");
        long b0 = maxId(conn, "boutique");
        long a0 = maxId(conn, "adresse");
        long p0 = maxId(conn, "produit");
        long o0 = maxId(conn, "offre");
        long c0 = maxId(conn, "commande");
        long s0 = maxId(conn, "sous_commande");
        long l0 = maxId(conn, "ligne_commande");
        List<Long> categories = idsFeuilles(conn);
        if (categories.isEmpty()) {
            throw new SQLException("Chargez d'abord sql/data.sql (il faut au moins une catégorie).");
        }
        String sel = MotDePasseUtil.genererSel();
        String hash = MotDePasseUtil.hacher(MOT_DE_PASSE, sel);

        // --- utilisateurs : vendeurs puis clients
        long vendeur0 = u0;
        long client0 = u0 + nbVendeurs;
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO utilisateur (id, nom, email, "
                + "mot_de_passe_hash, sel, telephone, role) VALUES (?,?,?,?,?,?,?)")) {
            for (int i = 1; i <= nbVendeurs; i++) {
                ligneUtilisateur(ps, vendeur0 + i, "Vendeur perf " + i, "perf.vendeur" + i + "@perf.test", hash, sel, "VENDEUR");
            }
            for (int i = 1; i <= nbClients; i++) {
                ligneUtilisateur(ps, client0 + i, "Client perf " + i, "perf.client" + i + "@perf.test", hash, sel, "CLIENT");
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO adresse (id, utilisateur_id, libelle, rue, "
                + "ville, pays, par_defaut) VALUES (?,?,?,?,?,?,TRUE)")) {
            for (int i = 1; i <= nbClients; i++) {
                ps.setLong(1, a0 + i);
                ps.setLong(2, client0 + i);
                ps.setString(3, "Domicile");
                ps.setString(4, "Rue " + i + ", quartier test");
                ps.setString(5, "Dakar");
                ps.setString(6, "Sénégal");
                ps.addBatch();
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO boutique (id, proprietaire_id, nom, description, "
                + "coordonnees_reversement, statut) VALUES (?,?,?,?,?,'VALIDEE')")) {
            for (int i = 1; i <= nbVendeurs; i++) {
                ps.setLong(1, b0 + i);
                ps.setLong(2, vendeur0 + i);
                ps.setString(3, "Boutique perf " + i);
                ps.setString(4, "Boutique générée pour les mesures de charge");
                ps.setString(5, "Wave 77 000 " + String.format("%04d", i));
                ps.addBatch();
            }
            ps.executeBatch();
        }
        conn.commit();
        System.out.println("Utilisateurs, adresses et boutiques : OK");

        // --- produits et attributs
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO produit (id, categorie_id, nom, description, "
                + "marque, date_creation) VALUES (?,?,?,?,?,?)");
             PreparedStatement attr = conn.prepareStatement("INSERT INTO attribut_produit (produit_id, nom, valeur) "
                     + "VALUES (?,?,?)")) {
            int enAttente = 0;
            for (int i = 1; i <= nbProduits; i++) {
                String type = choix(TYPES);
                String nom = type + " " + choix(MOTS) + " " + choix(MARQUES) + " n°" + i;
                ps.setLong(1, p0 + i);
                ps.setLong(2, categories.get(hasard.nextInt(categories.size())));
                ps.setString(3, nom);
                ps.setString(4, "Un " + type + " " + choix(MOTS) + " et " + choix(MOTS) + ", idéal pour la maison "
                        + "ou le travail. Référence " + i + ".");
                ps.setString(5, choix(MARQUES));
                ps.setTimestamp(6, Timestamp.valueOf(LocalDateTime.now().minusMinutes(nbProduits - i)));
                ps.addBatch();
                ajouterAttribut(attr, p0 + i, "couleur", choix(COULEURS));
                ajouterAttribut(attr, p0 + i, hasard.nextBoolean() ? "taille" : "matière",
                        hasard.nextBoolean() ? choix(TAILLES) : choix(MATIERES));
                if (++enAttente >= TAILLE_LOT) {
                    ps.executeBatch();
                    attr.executeBatch();
                    enAttente = 0;
                }
            }
            ps.executeBatch();
            attr.executeBatch();
        }
        conn.commit();
        System.out.println(nbProduits + " produits : OK");

        // --- offres : au moins une par produit, puis des offres supplémentaires (unicité boutique/produit/état)
        long[] offreBoutique = new long[nbOffres + 1];
        long[] offreProduit = new long[nbOffres + 1];
        BigDecimal[] offrePrix = new BigDecimal[nbOffres + 1];
        Set<String> deja = new HashSet<>();
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO offre (id, produit_id, boutique_id, etat, prix, "
                + "stock_physique, stock_reserve, seuil_alerte, actif) VALUES (?,?,?,?,?,?,0,5,TRUE)")) {
            int cree = 0;
            int essais = 0;
            while (cree < nbOffres && essais < nbOffres * 20) {
                essais++;
                long produit = cree < nbProduits ? p0 + 1 + cree : p0 + 1 + hasard.nextInt(nbProduits);
                long boutique = b0 + 1 + hasard.nextInt(nbVendeurs);
                String etat = hasard.nextInt(10) == 0 ? "OCCASION" : "NEUF";
                if (!deja.add(produit + "/" + boutique + "/" + etat)) {
                    continue;
                }
                cree++;
                BigDecimal prix = BigDecimal.valueOf(500 + hasard.nextInt(200) * 500L);
                ps.setLong(1, o0 + cree);
                ps.setLong(2, produit);
                ps.setLong(3, boutique);
                ps.setString(4, etat);
                ps.setBigDecimal(5, prix);
                ps.setInt(6, 20 + hasard.nextInt(300));
                ps.addBatch();
                offreBoutique[cree] = boutique;
                offreProduit[cree] = produit;
                offrePrix[cree] = prix;
                if (cree % TAILLE_LOT == 0) {
                    ps.executeBatch();
                }
            }
            ps.executeBatch();
        }
        conn.commit();
        System.out.println(nbOffres + " offres : OK");

        // --- commandes (1 à 3 vendeurs, 1 à 3 lignes par vendeur) déjà payées ou livrées
        String[] statuts = {"PAYEE", "LIVREE", "LIVREE", "LIVREE", "ANNULEE", "EXPIREE"};
        long sc = s0;
        long lc = l0;
        try (PreparedStatement cmd = conn.prepareStatement("INSERT INTO commande (id, numero, client_id, "
                + "adresse_livraison_id, statut, total, date_creation, date_expiration) VALUES (?,?,?,?,?,?,?,?)");
             PreparedStatement sous = conn.prepareStatement("INSERT INTO sous_commande (id, commande_id, boutique_id, "
                     + "statut, sous_total, total_commission, montant_net) VALUES (?,?,?,?,?,?,?)");
             PreparedStatement lig = conn.prepareStatement("INSERT INTO ligne_commande (id, sous_commande_id, offre_id, "
                     + "quantite, prix_unitaire, taux_commission, commission, montant_net) VALUES (?,?,?,?,?,?,?,?)")) {
            for (int i = 1; i <= nbCommandes; i++) {
                String statut = statuts[hasard.nextInt(statuts.length)];
                String statutSc = switch (statut) {
                    case "PAYEE" -> "PAYEE";
                    case "LIVREE" -> "LIVREE";
                    default -> "ANNULEE";
                };
                int client = 1 + hasard.nextInt(nbClients);
                LocalDateTime date = LocalDateTime.now().minusDays(hasard.nextInt(90)).minusMinutes(hasard.nextInt(1440));
                int nbSc = 1 + hasard.nextInt(3);
                Set<Long> boutiquesDeLaCommande = new HashSet<>();
                BigDecimal totalCommande = BigDecimal.ZERO;
                for (int k = 0; k < nbSc; k++) {
                    int offre = 1 + hasard.nextInt(nbOffres);
                    long boutique = offreBoutique[offre];
                    if (!boutiquesDeLaCommande.add(boutique)) {
                        continue;
                    }
                    sc++;
                    BigDecimal sousTotal = BigDecimal.ZERO;
                    BigDecimal commissions = BigDecimal.ZERO;
                    int nbLignes = 1 + hasard.nextInt(3);
                    Set<Integer> offresDeLaSc = new HashSet<>();
                    for (int m = 0; m < nbLignes; m++) {
                        int o = m == 0 ? offre : 1 + hasard.nextInt(nbOffres);
                        if (offreBoutique[o] != boutique || !offresDeLaSc.add(o)) {
                            continue;
                        }
                        int quantite = 1 + hasard.nextInt(3);
                        BigDecimal brut = offrePrix[o].multiply(BigDecimal.valueOf(quantite));
                        BigDecimal commission = brut.multiply(new BigDecimal("0.10")).setScale(2, java.math.RoundingMode.HALF_UP);
                        lc++;
                        lig.setLong(1, lc);
                        lig.setLong(2, sc);
                        lig.setLong(3, o0 + o);
                        lig.setInt(4, quantite);
                        lig.setBigDecimal(5, offrePrix[o]);
                        lig.setBigDecimal(6, new BigDecimal("0.1000"));
                        lig.setBigDecimal(7, commission);
                        lig.setBigDecimal(8, brut.subtract(commission));
                        lig.addBatch();
                        sousTotal = sousTotal.add(brut);
                        commissions = commissions.add(commission);
                    }
                    sous.setLong(1, sc);
                    sous.setLong(2, c0 + i);
                    sous.setLong(3, boutique);
                    sous.setString(4, statutSc);
                    sous.setBigDecimal(5, sousTotal);
                    sous.setBigDecimal(6, commissions);
                    sous.setBigDecimal(7, sousTotal.subtract(commissions));
                    sous.addBatch();
                    totalCommande = totalCommande.add(sousTotal);
                }
                cmd.setLong(1, c0 + i);
                cmd.setString(2, "CMD-P" + (c0 + i));
                cmd.setLong(3, client0 + client);
                cmd.setLong(4, a0 + client);
                cmd.setString(5, statut);
                cmd.setBigDecimal(6, totalCommande);
                cmd.setTimestamp(7, Timestamp.valueOf(date));
                cmd.setTimestamp(8, Timestamp.valueOf(date.plusMinutes(15)));
                cmd.addBatch();
                if (i % 500 == 0) {
                    // l'ordre commande -> sous-commande -> ligne respecte les clés étrangères
                    cmd.executeBatch();
                    sous.executeBatch();
                    lig.executeBatch();
                }
            }
            cmd.executeBatch();
            sous.executeBatch();
            lig.executeBatch();
        }
        conn.commit();
        System.out.println(nbCommandes + " commandes : OK");
    }

    private void ligneUtilisateur(PreparedStatement ps, long id, String nom, String email, String hash, String sel,
                                  String role) throws SQLException {
        ps.setLong(1, id);
        ps.setString(2, nom);
        ps.setString(3, email);
        ps.setString(4, hash);
        ps.setString(5, sel);
        ps.setString(6, "77" + String.format("%07d", id % 10_000_000));
        ps.setString(7, role);
        ps.addBatch();
    }

    private void ajouterAttribut(PreparedStatement ps, long produit, String nom, String valeur) throws SQLException {
        ps.setLong(1, produit);
        ps.setString(2, nom);
        ps.setString(3, valeur);
        ps.addBatch();
    }

    private String choix(String[] tableau) {
        return tableau[hasard.nextInt(tableau.length)];
    }

    private long maxId(Connection conn, String table) throws SQLException {
        // le nom de table vient d'une liste fixe du programme, jamais d'une saisie
        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(id), 0) FROM " + table)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private List<Long> idsFeuilles(Connection conn) throws SQLException {
        List<Long> ids = new ArrayList<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT c.id FROM categorie c WHERE NOT EXISTS "
                     + "(SELECT 1 FROM categorie e WHERE e.parent_id = c.id)")) {
            while (rs.next()) {
                ids.add(rs.getLong(1));
            }
        }
        return ids;
    }
}
