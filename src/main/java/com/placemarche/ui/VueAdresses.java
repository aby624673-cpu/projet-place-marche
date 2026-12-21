package com.placemarche.ui;

import com.placemarche.modele.Adresse;

import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import java.awt.BorderLayout;

/** EF-04 : plusieurs adresses de livraison, une par défaut. */
public class VueAdresses extends Vue {

    private final ModeleTableau<Adresse> modele = new ModeleTableau<>(
            ModeleTableau.<Adresse>texte("Libellé", Adresse::getLibelle),
            ModeleTableau.<Adresse>texte("Adresse", a -> a.getRue() + ", " + a.getVille()),
            ModeleTableau.<Adresse>texte("Pays", Adresse::getPays),
            ModeleTableau.<Adresse>texte("Par défaut", a -> a.isParDefaut() ? "Oui" : ""));
    private final JTable table = ModeleTableau.table(modele);
    private final JTextField libelle = new JTextField(18);
    private final JTextField rue = new JTextField(18);
    private final JTextField ville = new JTextField(18);
    private final JTextField region = new JTextField(18);
    private final JTextField pays = new JTextField("Sénégal", 18);
    private final JTextField telephone = new JTextField(18);
    private final JCheckBox parDefaut = new JCheckBox("Adresse par défaut");
    private final Formulaire formulaire = new Formulaire();

    public VueAdresses(FenetrePrincipale fenetre) {
        super(fenetre);
        add(Theme.titre("Mes adresses de livraison"), BorderLayout.NORTH);
        JPanel liste = new JPanel(new BorderLayout());
        liste.setOpaque(false);
        liste.add(new JScrollPane(table), BorderLayout.CENTER);
        liste.add(Theme.barre(Theme.bouton("Définir par défaut", this::definirDefaut),
                Theme.bouton("Supprimer", this::supprimer)), BorderLayout.SOUTH);
        add(liste, BorderLayout.CENTER);

        formulaire.ajouter("Libellé", libelle);
        formulaire.ajouter("Rue", rue);
        formulaire.ajouter("Ville", ville);
        formulaire.ajouter("Région", region);
        formulaire.ajouter("Pays", pays);
        formulaire.ajouter("Téléphone", telephone);
        formulaire.ajouterLigne(parDefaut);
        formulaire.ajouterLigne(Theme.boutonPrincipal("Ajouter l'adresse", this::ajouter));
        JPanel droite = new JPanel(new BorderLayout());
        droite.setOpaque(false);
        droite.add(Theme.sousTitre("Nouvelle adresse"), BorderLayout.NORTH);
        droite.add(formulaire, BorderLayout.CENTER);
        add(droite, BorderLayout.EAST);
    }

    @Override
    public void actualiser() {
        Taches.lancer(this, () -> services().adresses.lister(moi()), modele::setDonnees);
    }

    private void ajouter() {
        formulaire.effacerErreurs();
        Taches.lancer(this, () -> services().adresses.ajouter(moi(), libelle.getText(), rue.getText(),
                ville.getText(), region.getText(), pays.getText(), telephone.getText(), parDefaut.isSelected()),
                a -> {
                    libelle.setText("");
                    rue.setText("");
                    ville.setText("");
                    region.setText("");
                    telephone.setText("");
                    parDefaut.setSelected(false);
                    actualiser();
                }, erreur -> formulaire.signaler(this, erreur));
    }

    private void definirDefaut() {
        Adresse a = modele.selection(table);
        if (a == null) {
            Messages.info(this, "Sélectionnez une adresse.");
            return;
        }
        Taches.lancer(this, () -> {
            services().adresses.definirParDefaut(moi(), a.getId());
            return null;
        }, r -> actualiser());
    }

    private void supprimer() {
        Adresse a = modele.selection(table);
        if (a == null) {
            Messages.info(this, "Sélectionnez une adresse.");
            return;
        }
        if (Messages.confirmer(this, "Supprimer l'adresse « " + a.getLibelle() + " » ?")) {
            Taches.lancer(this, () -> {
                services().adresses.supprimer(moi(), a.getId());
                return null;
            }, r -> actualiser());
        }
    }
}
