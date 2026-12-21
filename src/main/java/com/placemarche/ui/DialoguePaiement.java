package com.placemarche.ui;

import com.placemarche.modele.Commande;
import com.placemarche.service.PasserellePaiement;
import com.placemarche.service.Session;
import com.placemarche.util.Formats;

import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.BorderLayout;

/** EF-20 : paiement par carte via la passerelle (mode test). Les données de carte ne sont jamais conservées. */
public class DialoguePaiement extends JDialog {

    private final Commande commande;
    private final Runnable apres;
    private final JTextField numero = new JTextField(20);
    private final JTextField titulaire = new JTextField(20);
    private final JPasswordField cvv = new JPasswordField(5);
    private final Formulaire formulaire = new Formulaire();

    public DialoguePaiement(FenetrePrincipale parent, Commande commande, Runnable apres) {
        super(parent, "Paiement de la commande " + commande.getNumero(), true);
        this.commande = commande;
        this.apres = apres;
        formulaire.ajouter("Numéro de carte", numero);
        formulaire.ajouter("Titulaire", titulaire);
        formulaire.ajouter("Code CVV", cvv);
        formulaire.ajouterLigne(Theme.boutonPrincipal("Payer " + Formats.montant(commande.getTotal()), this::payer));

        JLabel info = new JLabel("<html>Mode test — carte acceptée : <b>4242 4242 4242 4242</b> ; "
                + "refusée : 4000 0000 0000 0002.<br>À payer avant le "
                + Formats.dateHeure(commande.getDateExpiration()) + " (15 minutes), sinon la commande expire.</html>");
        info.setBorder(Theme.marge(8));
        JPanel corps = new JPanel(new BorderLayout());
        corps.setBorder(Theme.marge(14));
        corps.add(Theme.titre("Paiement sécurisé"), BorderLayout.NORTH);
        corps.add(formulaire, BorderLayout.CENTER);
        corps.add(info, BorderLayout.SOUTH);
        setContentPane(corps);
        pack();
        setLocationRelativeTo(parent);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                apres.run();
            }
        });
    }

    private void payer() {
        formulaire.effacerErreurs();
        // La date d'expiration n'est pas demandée : elle n'est pas nécessaire au paiement de test
        PasserellePaiement.Carte carte = PasserellePaiement.Carte.sansExpiration(numero.getText(),
                titulaire.getText(), new String(cvv.getPassword()));
        Taches.lancer(this, () -> Application.services().paiements.payer(Session.utilisateur(), commande.getId(),
                carte), paiement -> {
            Messages.info(this, "Paiement accepté. Merci ! Votre commande " + commande.getNumero()
                    + " est en cours de traitement.");
            dispose();
        }, erreur -> formulaire.signaler(this, erreur));
    }
}
