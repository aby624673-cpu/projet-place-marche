package com.placemarche;

import com.placemarche.ui.Application;
import com.placemarche.ui.FenetreConnexion;
import com.placemarche.ui.Messages;
import com.placemarche.ui.Theme;
import com.placemarche.util.DatabaseUtil;

import javax.swing.SwingUtilities;
import java.sql.Connection;

/**
 * Point d'entrée. mvn exec:java lance l'interface Swing ; l'option --test-connexion vérifie seulement la base.
 */
public class App {

    public static void main(String[] args) {
        if (args.length > 0 && "--test-connexion".equals(args[0])) {
            try (Connection conn = DatabaseUtil.getConnection()) {
                System.out.println("CONNEXION OK !");
            } catch (Exception e) {
                System.out.println("ECHEC CONNEXION : " + e.getMessage());
            } finally {
                DatabaseUtil.fermer();
            }
            return;
        }
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> Messages.texte(e));   // journalise sans planter
        SwingUtilities.invokeLater(() -> {
            Theme.appliquer();
            // RG-06 : les commandes non payées depuis 15 minutes expirent (vérification toutes les 30 s)
            Application.services().expiration.demarrer(30);
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                Application.services().expiration.arreter();
                DatabaseUtil.fermer();
            }));
            new FenetreConnexion().setVisible(true);
        });
    }
}
