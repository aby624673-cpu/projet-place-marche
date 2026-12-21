package com.placemarche.ui;

import com.placemarche.modele.Utilisateur;
import com.placemarche.service.Session;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;

import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;

/** EF-29 : connexion et inscription ; le visiteur peut parcourir le catalogue sans compte. */

public class FenetreConnexion extends JFrame {

    private final JPasswordField motDePasse = new JPasswordField(24);
    private final JTextField email = new JTextField(24);
    private final Formulaire formConnexion = new Formulaire();

    private final JTextField nom = new JTextField(24);
    private final JTextField emailInscription = new JTextField(24);
    private final JTextField telephone = new JTextField(24);
    private final JPasswordField mdpInscription = new JPasswordField(24);
    private final JPasswordField confirmation = new JPasswordField(24);
    private final Formulaire formInscription = new Formulaire();

    public FenetreConnexion() {
        super("Place de marché — Connexion");
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JPanel racine = new JPanel(new GridLayout(1, 2));
        racine.add(panneauMarque());
        racine.add(panneauFormulaires());
        setContentPane(racine);

        setSize(1000, 620);
        setMinimumSize(new Dimension(900, 580));
        setLocationRelativeTo(null);
    }

    // ------------------------------------------------------------------ colonne de gauche : l'accroche

    private JPanel panneauMarque() {
        Theme.PanneauDegrade p = new Theme.PanneauDegrade(Theme.VERT, Theme.TURQUOISE);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createEmptyBorder(48, 44, 36, 44));

        p.add(etiquette("PLACE DE MARCHÉ", 13f, Font.BOLD, Theme.OR));
        p.add(Box.createVerticalStrut(10));
        p.add(etiquette("<html>Achetez local,<br>en une seule commande.</html>", 34f, Font.BOLD, Color.WHITE));
        p.add(Box.createVerticalStrut(14));
        p.add(etiquette("<html>Les produits de dizaines d'artisans et de commerçants,<br>réunis au même endroit.</html>",
                15f, Font.PLAIN, new Color(0xE3, 0xF1, 0xEE)));
        p.add(Box.createVerticalStrut(30));
        p.add(avantage("Plusieurs vendeurs, un seul paiement"));
        p.add(avantage("Suivi de colis jusqu'à la livraison"));
        p.add(avantage("Annulation avec remboursement intégral"));
        p.add(avantage("Vendez vos propres produits en ouvrant une boutique"));
        p.add(Box.createVerticalGlue());

        JButton visiteur = new JButton("Parcourir le catalogue sans compte");
        visiteur.setFont(Theme.police(Font.BOLD, 14f));
        visiteur.setForeground(Color.WHITE);
        visiteur.setContentAreaFilled(false);
        visiteur.setFocusPainted(false);
        visiteur.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        visiteur.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Color.WHITE, 1, true),
                BorderFactory.createEmptyBorder(10, 18, 10, 18)));
        visiteur.setAlignmentX(Component.LEFT_ALIGNMENT);
        visiteur.addActionListener(e -> visiteur());
        p.add(visiteur);
        return p;
    }

    private JLabel avantage(String texte) {
        JLabel l = etiquette("✓  " + texte, 14f, Font.PLAIN, Color.WHITE);
        l.setBorder(BorderFactory.createEmptyBorder(5, 0, 5, 0));
        return l;
    }

    private static JLabel etiquette(String texte, float taille, int style, Color couleur) {
        JLabel l = new JLabel(texte);
        l.setFont(Theme.police(style, taille));
        l.setForeground(couleur);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    // ------------------------------------------------------------------ colonne de droite : les formulaires

    private JPanel panneauFormulaires() {
        formConnexion.ajouter("E-mail", email);
        formConnexion.ajouter("Mot de passe", motDePasse);
        formConnexion.ajouterLigne(Theme.boutonPrincipal("Se connecter", this::connecter));
        JButton oublie = new JButton("Mot de passe oublié ?");
        oublie.setBorderPainted(false);
        oublie.setContentAreaFilled(false);
        oublie.setForeground(Theme.TURQUOISE);
        oublie.setFont(Theme.police(Font.BOLD, 13f));
        oublie.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        oublie.addActionListener(e -> new DialogueReinitialisation(this, email.getText()).setVisible(true));
        formConnexion.ajouterLigne(oublie);
        motDePasse.addActionListener(e -> connecter());
        JPanel onglet1 = new JPanel(new BorderLayout());
        onglet1.setBorder(Theme.marge(18));
        onglet1.add(formConnexion, BorderLayout.NORTH);

        formInscription.ajouter("Nom complet", nom);
        formInscription.ajouter("E-mail", emailInscription);
        formInscription.ajouter("Téléphone", telephone);
        formInscription.ajouter("Mot de passe", mdpInscription);
        formInscription.ajouter("Confirmation", confirmation);
        formInscription.ajouterLigne(Theme.boutonPrincipal("Créer mon compte", this::inscrire));
        JPanel onglet2 = new JPanel(new BorderLayout());
        onglet2.setBorder(Theme.marge(18));
        onglet2.add(formInscription, BorderLayout.NORTH);

        JTabbedPane onglets = new JTabbedPane();
        onglets.setFont(Theme.police(Font.BOLD, 14f));
        onglets.addTab("Connexion", onglet1);
        onglets.addTab("Inscription", onglet2);

        JLabel titre = new JLabel("Bienvenue");
        titre.setFont(Theme.TITRE);
        titre.setForeground(Theme.VERT);
        JLabel aide = new JLabel("<html>Mot de passe : 8 caractères minimum, avec au moins une lettre et un chiffre.</html>");
        aide.setForeground(Theme.GRIS_TEXTE);

        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createEmptyBorder(40, 36, 24, 36));
        JPanel haut = new JPanel(new BorderLayout());
        haut.setOpaque(false);
        haut.add(titre, BorderLayout.NORTH);
        haut.add(new JLabel("Connectez-vous ou créez votre compte"), BorderLayout.SOUTH);
        p.add(haut, BorderLayout.NORTH);
        p.add(onglets, BorderLayout.CENTER);
        JPanel bas = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bas.setOpaque(false);
        bas.add(aide);
        p.add(bas, BorderLayout.SOUTH);
        return p;
    }

    private void connecter() {
        formConnexion.effacerErreurs();
        String mail = email.getText();
        String mdp = new String(motDePasse.getPassword());
        Taches.lancer(this, () -> Application.services().utilisateurs.connecter(mail, mdp), this::ouvrir,
                erreur -> {
                    motDePasse.setText("");
                    if (Messages.champ(erreur) != null) {
                        formConnexion.signaler(this, erreur);
                    } else {
                        formConnexion.erreurSur("Mot de passe", Messages.texte(erreur));
                    }
                });
    }

    private void inscrire() {
        formInscription.effacerErreurs();
        String mdp = new String(mdpInscription.getPassword());
        if (!mdp.equals(new String(confirmation.getPassword()))) {
            formInscription.erreurSur("Confirmation", "Les deux mots de passe sont différents.");
            return;
        }
        Taches.lancer(this, () -> Application.services().utilisateurs.inscrire(nom.getText(),
                emailInscription.getText(), mdp, telephone.getText()), this::ouvrir,
                erreur -> formInscription.signaler(this, erreur));
    }

    private void visiteur() {
        Session.fermer();
        new FenetrePrincipale().setVisible(true);
        dispose();
    }

    private void ouvrir(Utilisateur utilisateur) {
        Session.ouvrir(utilisateur);
        new FenetrePrincipale().setVisible(true);
        dispose();
    }
}
