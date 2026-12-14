package com.placemarche.util;

import java.util.concurrent.ConcurrentHashMap;

/** Protection contre la force brute : après N échecs de connexion, le compte est bloqué un moment. */
public final class LimiteurTentatives {

    private record Etat(int echecs, long debutNanos, long bloqueJusquaNanos) {
    }

    private final ConcurrentHashMap<String, Etat> etats = new ConcurrentHashMap<>();
    private final int maxEchecs;
    private final long fenetreNanos;
    private final long blocageNanos;

    public LimiteurTentatives(int maxEchecs, long fenetreMs, long blocageMs) {
        this.maxEchecs = maxEchecs;
        this.fenetreNanos = fenetreMs * 1_000_000L;
        this.blocageNanos = blocageMs * 1_000_000L;
    }

    /** Renvoie le nombre de secondes restantes de blocage (0 si la connexion est autorisée). */
    public long secondesRestantes(String cle) {
        Etat etat = etats.get(cle);
        if (etat == null) {
            return 0;
        }
        long reste = etat.bloqueJusquaNanos() - System.nanoTime();
        return reste > 0 ? (reste / 1_000_000_000L) + 1 : 0;
    }

    public void enregistrerEchec(String cle) {
        long maintenant = System.nanoTime();
        etats.compute(cle, (k, ancien) -> {
            boolean nouvelleFenetre = ancien == null || maintenant - ancien.debutNanos() > fenetreNanos;
            int echecs = nouvelleFenetre ? 1 : ancien.echecs() + 1;
            long debut = nouvelleFenetre ? maintenant : ancien.debutNanos();
            if (echecs >= maxEchecs) {
                return new Etat(0, maintenant, maintenant + blocageNanos);
            }
            if (nouvelleFenetre) {
                return new Etat(1, debut, 0);
            }
            return new Etat(echecs, ancien.debutNanos(), ancien.bloqueJusquaNanos());
        });
    }

    public void reinitialiser(String cle) {
        etats.remove(cle);
    }
}
