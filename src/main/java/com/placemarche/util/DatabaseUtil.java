package com.placemarche.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Accès à la base. La configuration vient de config.properties (dans le classpath) et peut être
 * surchargée, sans recompiler, par :
 *  - un fichier externe : -Dconfig=/chemin/config.properties (ou variable PLACEMARCHE_CONFIG) ;
 *  - des variables d'environnement : DB_URL, DB_USER, DB_PASSWORD (le mot de passe n'a donc pas à rester dans le dépôt).
 * Les connexions viennent d'un pool écrit à la main (db.pool.taille = 0 pour une connexion par requête).
 */
public final class DatabaseUtil {

    private static final Properties CONFIG = charger();
    private static volatile PoolConnexions pool;

    private DatabaseUtil() {
    }

    private static Properties charger() {
        Properties proprietes = new Properties();
        try (InputStream flux = DatabaseUtil.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (flux == null) {
                throw new IllegalStateException("Fichier config.properties introuvable.");
            }
            proprietes.load(flux);
        } catch (IOException e) {
            throw new IllegalStateException("Lecture de config.properties impossible.", e);
        }
        String externe = System.getProperty("config", System.getenv("PLACEMARCHE_CONFIG"));
        if (externe != null && !externe.isBlank()) {
            Path chemin = Paths.get(externe.trim());
            try (InputStream flux = Files.newInputStream(chemin)) {
                proprietes.load(flux);
            } catch (IOException e) {
                throw new IllegalStateException("Lecture du fichier de configuration impossible : " + chemin, e);
            }
        }
        // -Ddb.pool.taille=0 -Dcache.actif=false ... : utile pour comparer les campagnes de mesure
        for (String cle : System.getProperties().stringPropertyNames()) {
            if (cle.startsWith("db.") || cle.startsWith("cache.") || cle.startsWith("recherche.")) {
                proprietes.setProperty(cle, System.getProperty(cle));
            }
        }
        surcharger(proprietes, "db.url", "DB_URL");
        surcharger(proprietes, "db.user", "DB_USER");
        surcharger(proprietes, "db.password", "DB_PASSWORD");
        return proprietes;
    }

    private static void surcharger(Properties proprietes, String cle, String variable) {
        String valeur = System.getenv(variable);
        if (valeur != null && !valeur.isEmpty()) {
            proprietes.setProperty(cle, valeur);
        }
    }

    private static String valeur(String cle) {
        String valeur = CONFIG.getProperty(cle);
        if (valeur == null) {
            throw new IllegalStateException("Clé manquante dans config.properties : " + cle);
        }
        return valeur.trim();   // enlève les espaces invisibles en fin de ligne
    }

    public static int proprieteEntier(String cle, int defaut) {
        String valeur = CONFIG.getProperty(cle);
        if (valeur == null || valeur.isBlank()) {
            return defaut;
        }
        try {
            return Integer.parseInt(valeur.trim());
        } catch (NumberFormatException e) {
            throw new IllegalStateException("Valeur entière invalide pour " + cle + " : " + valeur);
        }
    }

    public static boolean proprieteBool(String cle, boolean defaut) {
        String valeur = CONFIG.getProperty(cle);
        return valeur == null || valeur.isBlank() ? defaut : Boolean.parseBoolean(valeur.trim());
    }

    public static String propriete(String cle, String defaut) {
        String valeur = CONFIG.getProperty(cle);
        return valeur == null || valeur.isBlank() ? defaut : valeur.trim();
    }

    private static Connection ouvrir() throws SQLException {
        return DriverManager.getConnection(valeur("db.url"), valeur("db.user"), valeur("db.password"));
    }

    public static Connection getConnection() throws SQLException {
        int taille = proprieteEntier("db.pool.taille", 10);
        if (taille <= 0) {
            return ouvrir();
        }
        PoolConnexions p = pool;
        if (p == null) {
            synchronized (DatabaseUtil.class) {
                if (pool == null) {
                    pool = new PoolConnexions(DatabaseUtil::ouvrir, taille,
                            proprieteEntier("db.pool.attente.ms", 10_000));
                }
                p = pool;
            }
        }
        return p.emprunter();
    }

    /** Ferme le pool (arrêt de l'application). */
    public static void fermer() {
        synchronized (DatabaseUtil.class) {
            if (pool != null) {
                pool.close();
                pool = null;
            }
        }
    }
}
