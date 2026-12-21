package com.placemarche.util;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** Pool de connexions écrit à la main (exigence non fonctionnelle) : testé avec de fausses connexions. */
class PoolConnexionsTest {

    private final AtomicInteger creees = new AtomicInteger();
    private final AtomicInteger fermees = new AtomicInteger();

    private Connection fausseConnexion() {
        boolean[] autoCommit = {true};
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[]{Connection.class},
                (p, m, a) -> switch (m.getName()) {
                    case "isClosed" -> false;
                    case "isValid" -> true;
                    case "close" -> {
                        fermees.incrementAndGet();
                        yield null;
                    }
                    case "getAutoCommit" -> autoCommit[0];
                    case "setAutoCommit" -> {
                        autoCommit[0] = (Boolean) a[0];
                        yield null;
                    }
                    case "hashCode" -> System.identityHashCode(p);
                    case "equals" -> p == a[0];
                    default -> null;
                });
    }

    private PoolConnexions pool(int taille, long attenteMs) {
        return new PoolConnexions(() -> {
            creees.incrementAndGet();
            return fausseConnexion();
        }, taille, attenteMs);
    }

    @Test
    void une_connexion_rendue_est_reutilisee() throws SQLException {
        try (PoolConnexions pool = pool(2, 200)) {
            Connection c1 = pool.emprunter();
            c1.close();
            Connection c2 = pool.emprunter();
            c2.close();
            assertEquals(1, creees.get());
            assertEquals(1, pool.connexionsLibres());
        }
    }

    @Test
    void le_pool_sature_refuse_apres_le_delai() throws SQLException {
        try (PoolConnexions pool = pool(1, 100)) {
            Connection occupee = pool.emprunter();
            assertThrows(SQLException.class, pool::emprunter);
            occupee.close();
            assertDoesNotThrow(() -> pool.emprunter().close());
        }
    }

    @Test
    void fermer_deux_fois_ne_rend_qu_une_fois() throws SQLException {
        try (PoolConnexions pool = pool(3, 100)) {
            Connection c = pool.emprunter();
            c.close();
            c.close();
            assertEquals(1, pool.connexionsLibres());
        }
    }

    @Test
    void sous_charge_le_nombre_de_connexions_ne_depasse_jamais_la_taille() throws Exception {
        try (PoolConnexions pool = pool(5, 5_000)) {
            ExecutorService executeur = Executors.newFixedThreadPool(40);
            List<Future<?>> taches = new ArrayList<>();
            for (int i = 0; i < 400; i++) {
                taches.add(executeur.submit(() -> {
                    Connection c = pool.emprunter();
                    try {
                        Thread.sleep(1);
                    } finally {
                        c.close();
                    }
                    return null;
                }));
            }
            for (Future<?> f : taches) {
                f.get(30, TimeUnit.SECONDS);
            }
            executeur.shutdown();
            assertTrue(creees.get() <= 5, "connexions créées : " + creees.get());
        }
    }

    @Test
    void une_transaction_oubliee_est_annulee_au_retour_dans_le_pool() throws SQLException {
        try (PoolConnexions pool = pool(1, 100)) {
            Connection c = pool.emprunter();
            c.setAutoCommit(false);
            c.close();
            Connection suivante = pool.emprunter();
            assertTrue(suivante.getAutoCommit());
            suivante.close();
        }
    }
}
