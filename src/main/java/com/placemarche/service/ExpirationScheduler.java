package com.placemarche.service;

import com.placemarche.util.Journal;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ExpirationScheduler {

    private final CommandeService commandeService;
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "expiration-commandes");
        thread.setDaemon(true);          // ne bloque pas la fermeture de l'application
        return thread;
    });

    public ExpirationScheduler(CommandeService commandeService) {
        this.commandeService = commandeService;
    }

    public void demarrer(long periodeEnSecondes) {
        executor.scheduleWithFixedDelay(() -> {
            try {
                int expirees = commandeService.expirerCommandesNonPayees();
                if (expirees > 0) {
                    Journal.ecrire(expirees + " commande(s) expirée(s), stock libéré (RG-06)");
                }
            } catch (RuntimeException e) {
                // Sans ce catch, une seule erreur arrêterait définitivement le traitement planifié
                Journal.ecrire("Erreur pendant l'expiration des commandes : " + e.getMessage());
            }
        }, periodeEnSecondes, periodeEnSecondes, TimeUnit.SECONDS);
    }

    public void arreter() {
        executor.shutdownNow();
    }
}