package com.placemarche.util;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Pool de connexions écrit à la main (BlockingQueue).
 * Les connexions sont créées à la demande jusqu'à la taille maximale ; close() sur la connexion
 * prêtée la rend au pool au lieu de la fermer.
 */
public final class PoolConnexions implements AutoCloseable {

    @FunctionalInterface
    public interface Fabrique {
        Connection creer() throws SQLException;
    }

    private final BlockingQueue<Connection> libres;
    private final Fabrique fabrique;
    private final int tailleMax;
    private final long delaiAttenteMs;
    private final AtomicInteger creees = new AtomicInteger();
    private volatile boolean ferme;

    public PoolConnexions(Fabrique fabrique, int tailleMax, long delaiAttenteMs) {
        if (tailleMax < 1) {
            throw new IllegalArgumentException("La taille du pool doit être au moins 1.");
        }
        this.fabrique = fabrique;
        this.tailleMax = tailleMax;
        this.delaiAttenteMs = delaiAttenteMs;
        this.libres = new ArrayBlockingQueue<>(tailleMax);
    }

    public Connection emprunter() throws SQLException {
        if (ferme) {
            throw new SQLException("Le pool de connexions est fermé.");
        }
        long limite = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(delaiAttenteMs);
        while (true) {
            Connection reelle = libres.poll();
            if (reelle == null) {
                reelle = creerSiPossible();
            }
            if (reelle == null) {
                long reste = limite - System.nanoTime();
                if (reste <= 0) {
                    throw new SQLException("Aucune connexion disponible (pool saturé, " + tailleMax + " connexions).");
                }
                try {
                    reelle = libres.poll(reste, TimeUnit.NANOSECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new SQLException("Attente d'une connexion interrompue.", e);
                }
                if (reelle == null) {
                    continue;
                }
            }
            if (estValide(reelle)) {
                return envelopper(reelle);
            }
            abandonner(reelle);
        }
    }

    private Connection creerSiPossible() throws SQLException {
        while (true) {
            int courant = creees.get();
            if (courant >= tailleMax) {
                return null;
            }
            if (creees.compareAndSet(courant, courant + 1)) {
                try {
                    return fabrique.creer();
                } catch (SQLException | RuntimeException e) {
                    creees.decrementAndGet();
                    throw e;
                }
            }
        }
    }

    private boolean estValide(Connection c) {
        try {
            return !c.isClosed() && c.isValid(2);
        } catch (SQLException e) {
            return false;
        }
    }

    private void abandonner(Connection c) {
        creees.decrementAndGet();
        try {
            c.close();
        } catch (SQLException ignore) {
            // connexion déjà inutilisable
        }
    }

    private void rendre(Connection reelle) {
        try {
            if (!reelle.getAutoCommit()) {
                reelle.rollback();
                reelle.setAutoCommit(true);
            }
        } catch (SQLException e) {
            abandonner(reelle);
            return;
        }
        if (ferme || !libres.offer(reelle)) {
            abandonner(reelle);
        }
    }

    private Connection envelopper(Connection reelle) {
        AtomicBoolean rendue = new AtomicBoolean();
        InvocationHandler gestionnaire = (proxy, methode, args) -> {
            if ("close".equals(methode.getName())) {
                if (rendue.compareAndSet(false, true)) {
                    rendre(reelle);
                }
                return null;
            }
            if ("isClosed".equals(methode.getName())) {
                return rendue.get() || reelle.isClosed();
            }
            if (rendue.get()) {
                throw new SQLException("Connexion déjà rendue au pool.");
            }
            try {
                return methode.invoke(reelle, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        };
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class}, gestionnaire);
    }

    public int connexionsCreees() {
        return creees.get();
    }

    public int connexionsLibres() {
        return libres.size();
    }

    @Override
    public void close() {
        ferme = true;
        Connection c;
        while ((c = libres.poll()) != null) {
            try {
                c.close();
            } catch (SQLException ignore) {
                // arrêt de l'application
            }
        }
    }
}
