package com.placemarche.ui;

import com.placemarche.modele.Utilisateur;
import com.placemarche.service.Session;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;

/** EF-29 : écran de connexion et d'inscription ; le visiteur peut parcourir le catalogue sans compte. */
public class FenetreConnexion extends JFrame {

    private final JTextField email = new JTextField(24);
    private final JPasswordField motDePasse = new JPasswordField(24);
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

        JPanel entete = new JPanel(new BorderLayout());
        entete.setBackground(Theme.VERT);
        entete.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        JLabel titre = new JLabel("Place de marché multi-vendeurs");
        titre.setForeground(Color.WHITE);
        titre.setFont(Theme.TITRE);
        JLabel sous = new JLabel("Le client achète, le vendeur expédie, la plateforme encaisse");
        sous.setForeground(Theme.VERT_CLAIR);
        entete.add(titre, BorderLayout.NORTH);
        entete.add(sous, BorderLayout.SOUTH);

        formConnexion.ajouter("E-mail", email);
        formConnexion.ajouter("Mot de passe", motDePasse);
        formConnexion.ajouterLigne(Theme.boutonPrincipal("Se connecter", this::connecter));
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
        onglets.addTab("Connexion", onglet1);
        onglets.addTab("Inscription", onglet2);

        JPanel pied = new JPanel(new FlowLayout(FlowLayout.CENTER));
        pied.add(Theme.bouton("Parcourir le catalogue sans compte", this::visiteur));
        JLabel aide = new JLabel("Mot de passe : 8 caractères minimum, avec au moins une lettre et un chiffre.",
                SwingConstants.CENTER);
        aide.setForeground(Color.GRAY);
        JPanel bas = new JPanel(new BorderLayout());
        bas.add(pied, BorderLayout.NORTH);
        bas.add(aide, BorderLayout.SOUTH);
        bas.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));

        add(entete, BorderLayout.NORTH);
        add(onglets, BorderLayout.CENTER);
        add(bas, BorderLayout.SOUTH);
        setSize(520, 560);
        setLocationRelativeTo(null);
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
