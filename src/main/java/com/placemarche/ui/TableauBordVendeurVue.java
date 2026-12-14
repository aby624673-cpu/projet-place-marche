package com.placemarche.ui;

import com.placemarche.modele.Offre;
import com.placemarche.util.Formats;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import java.awt.BorderLayout;
import java.awt.GridLayout;

/** EF-31 : sous-commandes à traiter, offres sous le seuil d'alerte, chiffre d'affaires du mois. */
public class TableauBordVendeurVue extends Vue {

    private final SelecteurBoutique boutique = new SelecteurBoutique();
    private final JLabel aTraiter = new JLabel("—");
    private final JLabel chiffre = new JLabel("—");
    private final JLabel seuil = new JLabel("—");
    private final ModeleTableau<Offre> modele = new ModeleTableau<>(
            ModeleTableau.<Offre>texte("Offre n°", o -> String.valueOf(o.getId())),
            ModeleTableau.<Offre>texte("État", o -> o.getEtat().name().toLowerCase()),
            ModeleTableau.<Offre>entier("Stock disponible", Offre::stockDisponible),
            ModeleTableau.<Offre>entier("Seuil d'alerte", Offre::getSeuilAlerte));
    private final JTable table = ModeleTableau.table(modele);

    public TableauBordVendeurVue(FenetrePrincipale fenetre) {
        super(fenetre);
        JPanel haut = new JPanel(new BorderLayout());
        haut.setOpaque(false);
        haut.add(Theme.titre("Tableau de bord vendeur"), BorderLayout.NORTH);
        haut.add(Theme.barre(new JLabel("Boutique"), boutique), BorderLayout.CENTER);
        JPanel cartes = new JPanel(new GridLayout(1, 3, 12, 0));
        cartes.setOpaque(false);
        cartes.add(Theme.carte("Sous-commandes à traiter", aTraiter));
        cartes.add(Theme.carte("Chiffre d'affaires du mois", chiffre));
        cartes.add(Theme.carte("Offres sous le seuil d'alerte", seuil));
        haut.add(cartes, BorderLayout.SOUTH);
        add(haut, BorderLayout.NORTH);
        JPanel centre = new JPanel(new BorderLayout());
        centre.setOpaque(false);
        centre.add(Theme.sousTitre("Offres à réapprovisionner"), BorderLayout.NORTH);
        centre.add(new JScrollPane(table), BorderLayout.CENTER);
        add(centre, BorderLayout.CENTER);
        boutique.addActionListener(e -> charger());
    }

    @Override
    public void actualiser() {
        boutique.charger(this, this::charger);
    }

    private void charger() {
        if (boutique.courante() == null) {
            aTraiter.setText("—");
            chiffre.setText("—");
            seuil.setText("—");
            modele.setDonnees(java.util.List.of());
            return;
        }
        long id = boutique.courante().getId();
        Taches.lancer(this, () -> services().releves.tableauBordVendeur(moi(), id), t -> {
            aTraiter.setText(String.valueOf(t.sousCommandesATraiter()));
            chiffre.setText(Formats.montant(t.caDuMois()));
            seuil.setText(String.valueOf(t.offresSousSeuil().size()));
            modele.setDonnees(t.offresSousSeuil());
        });
    }
}
