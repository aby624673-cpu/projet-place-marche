package com.placemarche.ui;

import com.placemarche.dao.DaoException;
import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.AuthentificationException;
import com.placemarche.modele.StockInsuffisantException;
import com.placemarche.modele.ValidationException;
import com.placemarche.util.Journal;

import javax.swing.JOptionPane;
import java.awt.Component;
import java.util.concurrent.ExecutionException;

/** Messages en français ; les erreurs techniques sont journalisées et jamais montrées en détail. */
public final class Messages {

    private Messages() {
    }

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Information", JOptionPane.INFORMATION_MESSAGE);
    }

    /** Confirmation avant une action irréversible (annuler une commande, suspendre une boutique...). */
    public static boolean confirmer(Component parent, String message) {
        return JOptionPane.showConfirmDialog(parent, message, "Confirmation", JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    public static void erreur(Component parent, Throwable erreur) {
        Throwable cause = erreur;
        while ((cause instanceof ExecutionException || cause instanceof java.lang.reflect.InvocationTargetException)
                && cause.getCause() != null) {
            cause = cause.getCause();
        }
        JOptionPane.showMessageDialog(parent, texte(cause), "Erreur", JOptionPane.ERROR_MESSAGE);
    }

    public static String texte(Throwable cause) {
        if (cause instanceof ValidationException || cause instanceof AuthentificationException
                || cause instanceof AccesRefuseException || cause instanceof StockInsuffisantException) {
            return cause.getMessage();
        }
        Journal.ecrire("ERREUR TECHNIQUE : " + cause);
        if (cause instanceof DaoException) {
            return "Impossible d'accéder à la base de données. Vérifiez que MySQL est démarré, puis réessayez.";
        }
        return "Une erreur inattendue est survenue. Réessayez ; si elle persiste, contactez l'administrateur.";
    }

    public static ValidationException champ(Throwable cause) {
        Throwable t = cause;
        while ((t instanceof ExecutionException) && t.getCause() != null) {
            t = t.getCause();
        }
        return t instanceof ValidationException v ? v : null;
    }
}
