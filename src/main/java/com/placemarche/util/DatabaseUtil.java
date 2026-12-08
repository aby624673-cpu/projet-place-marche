package com.placemarche.util;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public final class DatabaseUtil {

    private static final Properties CONFIG = charger();

    private DatabaseUtil() {
    }

    private static Properties charger() {
        Properties proprietes = new Properties();
        try (InputStream flux = DatabaseUtil.class.getClassLoader()
                .getResourceAsStream("config.properties")) {
            if (flux == null) {
                throw new IllegalStateException("Fichier config.properties introuvable.");
            }
            proprietes.load(flux);
        } catch (IOException e) {
            throw new IllegalStateException("Lecture de config.properties impossible.", e);
        }
        return proprietes;
    }

    private static String valeur(String cle) {
        String valeur = CONFIG.getProperty(cle);
        if (valeur == null) {
            throw new IllegalStateException("Clé manquante dans config.properties : " + cle);
        }
        return valeur.trim();   // enlève les espaces invisibles en fin de ligne
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(valeur("db.url"), valeur("db.user"), valeur("db.password"));
    }
}