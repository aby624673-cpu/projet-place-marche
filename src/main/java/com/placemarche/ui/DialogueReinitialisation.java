package com.placemarche.ui;

import com.placemarche.util.DatabaseUtil;

import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Frame;

/** Mot de passe oublié : 1) on demande un code pour son e-mail, 2) on saisit le code et un nouveau mot de passe. */
public class DialogueReinitialisation extends JDialog {

    private final JTextField email = new JTextField(24);
    private final Formulaire etape1 = new Formulaire();
    private final JLabel information = new JLabel(" ");

    private final JTextField code = new JTextField(10);
    private final JPasswordField nouveau = new JPasswordField(24);
    private final JPasswordField confirmation = new JPasswordField(24);
    private final Formulaire etape2 = new Formulaire();

    public DialogueReinitialisation(Frame parent, String emailInitial) {
        super(parent, "Mot de passe oublié", true);
        email.setText(emailInitial == null ? "" : emailInitial);

        etape1.ajouter("E-mail du compte", email);
        etape1.ajouterLigne(Theme.boutonPrincipal("Envoyer le code", this::demander));
        information.setBorder(Theme.marge(6));

        etape2.ajouter("Code reçu", code);
        etape2.ajouter("Nouveau mot de passe", nouveau);
        etape2.ajouter("Confirmation", confirmation);
        etape2.ajouterLigne(Theme.boutonPrincipal("Réinitialiser mon mot de passe", this::reinitialiser));

        JPanel haut = new JPanel(new BorderLayout());
        haut.setOpaque(false);
        haut.add(Theme.sousTitre("1. Recevoir un code"), BorderLayout.NORTH);
        haut.add(etape1, BorderLayout.CENTER);
        haut.add(information, BorderLayout.SOUTH);

        JPanel bas = new JPanel(new BorderLayout());
        bas.setOpaque(false);
        bas.add(Theme.sousTitre("2. Choisir un nouveau mot de passe"), BorderLayout.NORTH);
        bas.add(etape2, BorderLayout.CENTER);

        JPanel corps = new JPanel(new BorderLayout(0, 12));
        corps.setBorder(Theme.marge(18));
        corps.add(haut, BorderLayout.NORTH);
        corps.add(bas, BorderLayout.CENTER);
        setContentPane(corps);
        pack();
        setLocationRelativeTo(parent);
    }

    private void demander() {
        etape1.effacerErreurs();
        String adresse = email.getText();
        Taches.lancer(this, () -> Application.services().utilisateurs.demanderReinitialisation(adresse), codeDemo -> {
            if (codeDemo != null) {
                information.setText("<html><b>Mode démonstration</b> : votre code est <b>" + codeDemo
                        + "</b> (valable 15 minutes).<br>En production, il serait envoyé par e-mail.</html>");
            } else {
                information.setText("<html>Si cette adresse correspond à un compte, un code à 6 chiffres vient "
                        + "d'être envoyé (valable 15 minutes).</html>");
            }
            code.requestFocusInWindow();
        }, erreur -> {
            if (Messages.champ(erreur) != null) {
                etape1.signaler(this, erreur);
            } else {
                etape1.erreurSur("E-mail du compte", Messages.texte(erreur));
            }
        });
    }

    private void reinitialiser() {
        etape2.effacerErreurs();
        String nouveauMdp = new String(nouveau.getPassword());
        if (!nouveauMdp.equals(new String(confirmation.getPassword()))) {
            etape2.erreurSur("Confirmation", "Les deux mots de passe sont différents.");
            return;
        }
        String adresse = email.getText();
        String saisie = code.getText();
        Taches.lancer(this, () -> {
            Application.services().utilisateurs.reinitialiserMotDePasse(adresse, saisie, nouveauMdp);
            return Boolean.TRUE;
        }, ok -> {
            Messages.info(this, "Votre mot de passe a été réinitialisé. Vous pouvez vous connecter.");
            dispose();
        }, erreur -> {
            if (Messages.champ(erreur) != null) {
                etape2.signaler(this, erreur);
            } else {
                etape2.erreurSur("Code reçu", Messages.texte(erreur));
            }
        });
    }
}
