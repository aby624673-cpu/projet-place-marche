package com.placemarche.util;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Cache en mémoire avec durée de vie (ConcurrentHashMap), écrit à la main. */
public final class CacheTtl<K, V> {

    private record Entree<V>(V valeur, long expireANanos) {
    }

    private final ConcurrentHashMap<K, Entree<V>> donnees = new ConcurrentHashMap<>();
    private final long dureeNanos;
    private final int tailleMax;
    private volatile boolean actif;
    private final java.util.concurrent.atomic.LongAdder succes = new java.util.concurrent.atomic.LongAdder();
    private final java.util.concurrent.atomic.LongAdder echecs = new java.util.concurrent.atomic.LongAdder();

    public CacheTtl(long dureeMs, int tailleMax, boolean actif) {
        this.dureeNanos = dureeMs * 1_000_000L;
        this.tailleMax = tailleMax;
        this.actif = actif;
    }

    /** Renvoie la valeur en cache ou la calcule. Une valeur null n'est jamais mise en cache. */
    public V obtenir(K cle, Supplier<V> calcul) {
        if (!actif) {
            return calcul.get();
        }
        long maintenant = System.nanoTime();
        Entree<V> entree = donnees.get(cle);
        if (entree != null && entree.expireANanos() - maintenant > 0) {
            succes.increment();
            return entree.valeur();
        }
        echecs.increment();
        V valeur = calcul.get();
        if (valeur != null) {
            if (donnees.size() >= tailleMax) {
                purger(maintenant);
                if (donnees.size() >= tailleMax) {
                    donnees.clear();       // dernier recours : on repart d'un cache vide
                }
            }
            donnees.put(cle, new Entree<>(valeur, maintenant + dureeNanos));
        }
        return valeur;
    }

    private void purger(long maintenant) {
        donnees.entrySet().removeIf(e -> e.getValue().expireANanos() - maintenant <= 0);
    }

    public void invalider(K cle) {
        donnees.remove(cle);
    }

    public void invaliderSi(Predicate<K> condition) {
        donnees.keySet().removeIf(condition);
    }

    public void invaliderTout() {
        donnees.clear();
    }

    public int taille() {
        return donnees.size();
    }

    public void activer(boolean actif) {
        this.actif = actif;
        if (!actif) {
            donnees.clear();
        }
    }

    public long succes() {
        return succes.sum();
    }

    public long echecs() {
        return echecs.sum();
    }
}
