package com.placemarche.ui;

import com.placemarche.modele.Boutique;
import com.placemarche.modele.StatutBoutique;
import com.placemarche.util.Formats;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;

/** EF-02 : demande d'ouverture de boutique et suivi de son statut. */
public class VueMesBoutiques extends Vue {

    private final ModeleTableau<Boutique> modele = new ModeleTableau<>(
            ModeleTableau.<Boutique>texte("Boutique", Boutique::getNom),
            ModeleTableau.<Boutique>texte("Statut", b -> libelle(b.getStatut())),
            ModeleTableau.<Boutique>dateHeure("Demandée le", Boutique::getDateCreation));
    private final JTable table = ModeleTableau.table(modele);
    private final JTextField nom = new JTextField(22);
    private final JTextArea description = new JTextArea(4, 22);
    private final JTextField reversement = new JTextField(22);
    private final Formulaire formulaire = new Formulaire();

    public VueMesBoutiques(FenetrePrincipale fenetre) {
        super(fenetre);
        add(Theme.titre("Mes boutiques"), BorderLayout.NORTH);
        JPanel liste = new JPanel(new BorderLayout());
        liste.setOpaque(false);
        liste.add(new JScrollPane(table), BorderLayout.CENTER);
        liste.add(new JLabel("<html>Une boutique doit être validée par l'administrateur avant de publier des offres.<br>"
                + "Une fois validée, ouvrez à nouveau cet écran : votre espace vendeur apparaît.</html>"),
                BorderLayout.SOUTH);
        add(liste, BorderLayout.CENTER);

        description.setLineWrap(true);
        formulaire.ajouter("Nom de la boutique", nom);
        formulaire.ajouter("Description", new JScrollPane(description));
        formulaire.ajouter("Coordonnées de reversement", reversement);
        formulaire.ajouterLigne(Theme.boutonPrincipal("Envoyer la demande", this::demander));
        JPanel droite = new JPanel(new BorderLayout());
        droite.setOpaque(false);
        droite.add(Theme.sousTitre("Demande d'ouverture"), BorderLayout.NORTH);
        droite.add(formulaire, BorderLayout.CENTER);
        add(droite, BorderLayout.EAST);
    }

    static String libelle(StatutBoutique s) {
        return switch (s) {
            case EN_ATTENTE -> "En attente de validation";
            case VALIDEE -> "Validée";
            case SUSPENDUE -> "Suspendue";
        };
    }

    @Override
    public void actualiser() {
        fenetre.rafraichirRole();
        Taches.lancer(this, () -> services().boutiques.mesBoutiques(moi()), modele::setDonnees);
    }

    private void demander() {
        formulaire.effacerErreurs();
        Taches.lancer(this, () -> services().boutiques.demanderOuverture(moi(), nom.getText(),
                description.getText(), reversement.getText()), b -> {
            Messages.info(this, "Votre demande a été envoyée le " + Formats.date(b.getDateCreation())
                    + ". L'administrateur va l'examiner.");
            nom.setText("");
            description.setText("");
            reversement.setText("");
            actualiser();
        }, erreur -> formulaire.signaler(this, erreur));
    }
}
