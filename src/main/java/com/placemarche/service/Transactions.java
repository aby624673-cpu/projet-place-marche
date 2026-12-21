package com.placemarche.service;

import com.placemarche.dao.DaoException;
import com.placemarche.util.CachesCatalogue;
import com.placemarche.util.DatabaseUtil;

import java.sql.Connection;
import java.sql.SQLException;

public final class Transactions {

    @FunctionalInterface
    public interface Travail<T> {
        T executer(Connection conn) throws SQLException;
    }

    private Transactions() {
    }

    // Ouvre une connexion, exécute le travail, puis commit. En cas d'erreur : rollback.
    public static <T> T executer(Travail<T> travail) {
        CachesCatalogue.reinitialiserMarque();
        try (Connection conn = DatabaseUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                T resultat = travail.executer(conn);
                conn.commit();
                CachesCatalogue.invaliderSiModifie();     // après le commit seulement
                return resultat;
            } catch (SQLException | RuntimeException e) {
                CachesCatalogue.reinitialiserMarque();
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DaoException("Erreur d'accès à la base de données.", e);
        }
    }
}