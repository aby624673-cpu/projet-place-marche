package com.placemarche.ui;

import javax.swing.SwingWorker;
import java.awt.Component;
import java.awt.Cursor;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * Exécute un traitement long hors du thread graphique (SwingWorker) : l'écran ne se fige jamais.
 * Le résultat et les erreurs reviennent dans le thread graphique.
 */
public final class Taches {

    private Taches() {
    }

    public static <T> void lancer(Component parent, Callable<T> travail, Consumer<T> suite) {
        lancer(parent, travail, suite, erreur -> Messages.erreur(parent, erreur));
    }

    public static <T> void lancer(Component parent, Callable<T> travail, Consumer<T> suite,
                                  Consumer<Throwable> surErreur) {
        if (parent != null) {
            parent.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        }
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return travail.call();
            }

            @Override
            protected void done() {
                if (parent != null) {
                    parent.setCursor(Cursor.getDefaultCursor());
                }
                try {
                    suite.accept(get());
                } catch (java.util.concurrent.ExecutionException e) {
                    surErreur.accept(e.getCause() != null ? e.getCause() : e);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (RuntimeException e) {
                    surErreur.accept(e);
                }
            }
        }.execute();
    }
}
