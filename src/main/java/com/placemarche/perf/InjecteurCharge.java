package com.placemarche.perf;

import com.placemarche.modele.CritereRecherche;
import com.placemarche.modele.StockInsuffisantException;
import com.placemarche.modele.Tri;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;
import com.placemarche.service.PasserellePaiement;
import com.placemarche.service.Services;
import com.placemarche.util.DatabaseUtil;

import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Injecteur de charge (J4) : 100 threads pendant 5 minutes appellent directement la couche service.
 * Mélange : 70 % recherches à facettes, 20 % fiches produit, 10 % passages de commande (panier, commande, paiement).
 * Temps mesurés avec System.nanoTime() ; p95 et taux d'erreur calculés ici.
 *
 *   mvn -q exec:java -Dexec.mainClass=com.placemarche.perf.InjecteurCharge \
 *       -Dexec.args="--threads 100 --duree 300 --etiquette avant"
 *   Campagne « avant » : -Ddb.pool.taille=0 -Dcache.actif=false -Drecherche.fulltext=false (et index retirés)
 *   Campagne « après » : configuration par défaut.
 *
 * Erreurs : seules les erreurs techniques comptent dans le taux d'erreur. Un refus métier attendu (stock épuisé,
 * panier invalide) est compté à part : c'est le comportement correct sous concurrence.
 */
public final class InjecteurCharge {

    private enum Type { RECHERCHE, FICHE, COMMANDE }

    private static final class Mesures {
        final ConcurrentLinkedQueue<Long> durees = new ConcurrentLinkedQueue<>();
        final AtomicLong erreursTechniques = new AtomicLong();
        final AtomicLong refusMetier = new AtomicLong();
    }

    private static final String[] MOTS_RECHERCHE = {"casserole", "sandale", "boubou", "perceuse", "marteau", "vase",
            "robuste", "premium", "artisanal", "théière", "panier", "classique", "léger", "bois", "cuir"};
    private static final String[] MARQUES = {"Tefal", "Bosch", "Stanley", "Teranga", "Jolof", "Gorée"};
    private static final String[] COULEURS = {"rouge", "bleu", "vert", "noir", "blanc"};

    private final Mesures[] mesures = new Mesures[Type.values().length];
    private final Services services = new Services(new com.placemarche.service.PasserelleSimulee(),
            new com.placemarche.service.TransporteurSimule());
    private final List<Utilisateur> clients = new ArrayList<>();
    private final List<Long> adresses = new ArrayList<>();
    private long produitMin;
    private long produitMax;
    private long offreMin;
    private long offreMax;
    private long categorieMax;

    private InjecteurCharge() {
        for (int i = 0; i < mesures.length; i++) {
            mesures[i] = new Mesures();
        }
    }

    public static void main(String[] args) throws Exception {
        int threads = Peuplement.option(args, "--threads", 100);
        int duree = Peuplement.option(args, "--duree", 300);
        String etiquette = "campagne";
        for (int i = 0; i < args.length - 1; i++) {
            if ("--etiquette".equals(args[i])) {
                etiquette = args[i + 1];
            }
        }
        new InjecteurCharge().lancer(threads, duree, etiquette);
    }

    private void lancer(int threads, int dureeSecondes, String etiquette) throws Exception {
        preparer(Math.min(threads, 100));
        System.out.printf("Campagne « %s » : %d threads, %d s, pool=%s, cache=%s, fulltext=%s%n", etiquette, threads,
                dureeSecondes, DatabaseUtil.propriete("db.pool.taille", "10"), DatabaseUtil.propriete("cache.actif", "true"),
                DatabaseUtil.propriete("recherche.fulltext", "true"));
        long fin = System.nanoTime() + TimeUnit.SECONDS.toNanos(dureeSecondes);
        ExecutorService executeur = Executors.newFixedThreadPool(threads);
        long debut = System.nanoTime();
        for (int t = 0; t < threads; t++) {
            final int numero = t;
            executeur.submit(() -> boucle(numero, fin));
        }
        executeur.shutdown();
        executeur.awaitTermination(dureeSecondes + 120L, TimeUnit.SECONDS);
        double secondes = (System.nanoTime() - debut) / 1e9;
        String rapport = rapport(etiquette, secondes);
        System.out.println(rapport);
        ecrire(etiquette, rapport);
        DatabaseUtil.fermer();
    }

    // ------------------------------------------------------------------ préparation

    private void preparer(int nbClients) throws SQLException {
        try (Connection conn = DatabaseUtil.getConnection(); Statement st = conn.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT MIN(id), MAX(id) FROM produit")) {
                rs.next();
                produitMin = rs.getLong(1);
                produitMax = rs.getLong(2);
            }
            try (ResultSet rs = st.executeQuery("SELECT MIN(id), MAX(id) FROM offre WHERE actif = TRUE")) {
                rs.next();
                offreMin = rs.getLong(1);
                offreMax = rs.getLong(2);
            }
            try (ResultSet rs = st.executeQuery("SELECT MAX(id) FROM categorie")) {
                rs.next();
                categorieMax = rs.getLong(1);
            }
            if (produitMax == 0 || offreMax == 0) {
                throw new SQLException("La base est vide : exécutez d'abord le programme Peuplement.");
            }
            String sql = "SELECT u.email, a.id FROM utilisateur u JOIN adresse a ON a.utilisateur_id = u.id "
                    + "WHERE u.email LIKE 'perf.client%@perf.test' ORDER BY u.id LIMIT ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, nbClients);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        clients.add(services.utilisateurs.connecter(rs.getString(1), Peuplement.MOT_DE_PASSE));
                        adresses.add(rs.getLong(2));
                    }
                }
            }
        }
        if (clients.isEmpty()) {
            throw new SQLException("Aucun compte perf.client : exécutez d'abord le programme Peuplement.");
        }
    }

    // ------------------------------------------------------------------ boucle d'un thread

    private void boucle(int numero, long finNanos) {
        ThreadLocalRandom hasard = ThreadLocalRandom.current();
        Utilisateur client = clients.get(numero % clients.size());
        long adresse = adresses.get(numero % clients.size());
        while (System.nanoTime() < finNanos) {
            int tirage = hasard.nextInt(100);
            Type type = tirage < 70 ? Type.RECHERCHE : tirage < 90 ? Type.FICHE : Type.COMMANDE;
            Mesures m = mesures[type.ordinal()];
            long debut = System.nanoTime();
            try {
                switch (type) {
                    case RECHERCHE -> services.recherche.rechercher(critereAleatoire(hasard));
                    case FICHE -> services.recherche.fiche(produitMin + hasard.nextLong(produitMax - produitMin + 1));
                    case COMMANDE -> passerCommande(client, adresse, hasard);
                }
            } catch (ValidationException | StockInsuffisantException e) {
                m.refusMetier.incrementAndGet();
            } catch (RuntimeException e) {
                m.erreursTechniques.incrementAndGet();
            } finally {
                m.durees.add(System.nanoTime() - debut);
            }
        }
    }

    private CritereRecherche critereAleatoire(ThreadLocalRandom h) {
        CritereRecherche c = new CritereRecherche().page(1 + h.nextInt(5)).taille(20)
                .tri(Tri.values()[h.nextInt(Tri.values().length)]);
        if (h.nextInt(100) < 70) {
            c.texte(MOTS_RECHERCHE[h.nextInt(MOTS_RECHERCHE.length)]);
        }
        if (h.nextInt(100) < 30) {
            c.categorie(1 + h.nextLong(Math.max(1, categorieMax)));
        }
        if (h.nextInt(100) < 25) {
            c.prixMin(BigDecimal.valueOf(1000L * h.nextInt(20))).prixMax(BigDecimal.valueOf(30_000L + 1000L * h.nextInt(70)));
        }
        if (h.nextInt(100) < 20) {
            c.marque(MARQUES[h.nextInt(MARQUES.length)]);
        }
        if (h.nextInt(100) < 15) {
            c.attribut("couleur", COULEURS[h.nextInt(COULEURS.length)]);
        }
        if (h.nextInt(100) < 20) {
            c.disponibleSeulement(true);
        }
        return c;
    }

    // Panier -> commande (réservation du stock sous verrou) -> paiement (sortie du stock)
    private void passerCommande(Utilisateur client, long adresse, ThreadLocalRandom h) {
        services.paniers.vider(client);
        int lignes = 1 + h.nextInt(3);
        for (int i = 0; i < lignes; i++) {
            long offre = offreMin + h.nextLong(offreMax - offreMin + 1);
            try {
                services.paniers.ajouter(client, offre, 1 + h.nextInt(2));
            } catch (ValidationException | StockInsuffisantException e) {
                // offre inactive ou stock insuffisant : on continue avec le reste du panier
            }
        }
        var commande = services.commandes.creerDepuisPanier(client, adresse);
        services.paiements.payer(client, commande.getId(),
                new PasserellePaiement.Carte("4242424242424242", "Client perf", 12, java.time.Year.now().getValue() + 2, "123"));
    }

    // ------------------------------------------------------------------ résultats

    private String rapport(String etiquette, double secondes) throws SQLException {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("=== Résultats « %s » (durée réelle %.1f s) ===%n", etiquette, secondes));
        sb.append(String.format("%-22s %8s %8s %8s %8s %8s %10s %8s%n", "Type", "Requêtes", "moy ms", "p50 ms", "p95 ms",
                "max ms", "erreurs", "refus"));
        long totalRequetes = 0;
        long totalErreurs = 0;
        for (Type type : Type.values()) {
            Mesures m = mesures[type.ordinal()];
            long[] t = m.durees.stream().mapToLong(Long::longValue).sorted().toArray();
            totalRequetes += t.length;
            totalErreurs += m.erreursTechniques.get();
            if (t.length == 0) {
                continue;
            }
            double moyenne = Arrays.stream(t).average().orElse(0) / 1e6;
            sb.append(String.format("%-22s %8d %8.1f %8.1f %8.1f %8.1f %10d %8d%n", type, t.length, moyenne,
                    t[(int) (t.length * 0.50)] / 1e6, t[Math.min(t.length - 1, (int) Math.ceil(t.length * 0.95) - 1)] / 1e6,
                    t[t.length - 1] / 1e6, m.erreursTechniques.get(), m.refusMetier.get()));
        }
        sb.append(String.format("Débit : %.1f requêtes/s ; taux d'erreur technique : %.3f %%%n", totalRequetes / secondes,
                totalRequetes == 0 ? 0.0 : 100.0 * totalErreurs / totalRequetes));
        long survente = surventes();
        sb.append("Survente (stock négatif ou réservé > physique) : ").append(survente).append(" cas\n");
        return sb.toString();
    }

    private long surventes() throws SQLException {
        try (Connection conn = DatabaseUtil.getConnection(); Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM offre WHERE stock_physique < 0 OR stock_reserve < 0 "
                     + "OR stock_reserve > stock_physique")) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private void ecrire(String etiquette, String rapport) {
        Path dossier = Paths.get("docs");
        try {
            Files.createDirectories(dossier);
            try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(dossier.resolve("resultats-charge-" + etiquette + ".txt")))) {
                w.print(rapport);
            }
        } catch (IOException e) {
            System.err.println("Rapport non écrit : " + e.getMessage());
        }
    }
}
