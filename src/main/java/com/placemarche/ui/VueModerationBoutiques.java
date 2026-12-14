package com.placemarche.ui;

import com.placemarche.modele.Boutique;
import com.placemarche.modele.StatutBoutique;
import com.placemarche.util.Formats;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import java.awt.BorderLayout;

/** EF-03 : validation, suspension et réactivation des boutiques. */
public class VueModerationBoutiques extends Vue {

    private final JComboBox<StatutBoutique> filtre = new JComboBox<>(StatutBoutique.values());
    private final ModeleTableau<Boutique> modele = new ModeleTableau<>(
            ModeleTableau.<Boutique>texte("Boutique", Boutique::getNom),
            ModeleTableau.<Boutique>texte("Statut", b -> VueMesBoutiques.libelle(b.getStatut())),
            ModeleTableau.<Boutique>texte("Description", b -> b.getDescription() == null ? "" : b.getDescription()),
            ModeleTableau.<Boutique>texte("Reversement", b -> b.getCoordonneesReversement()),
            ModeleTableau.<Boutique>texte("Taux propre", b -> b.getTauxCommission() == null ? "—"
                    : Formats.pourcentage(b.getTauxCommission())),
            ModeleTableau.<Boutique>dateHeure("Demandée le", Boutique::getDateCreation));
    private final JTable table = ModeleTableau.table(modele);

    public VueModerationBoutiques(FenetrePrincipale fenetre) {
        super(fenetre);
        add(Theme.titre("Modération des boutiques"), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(Theme.barre(new JLabel("Afficher"), filtre, Theme.boutonPrincipal("Valider", this::valider),
                Theme.bouton("Suspendre", this::suspendre), Theme.bouton("Réactiver", this::reactiver)),
                BorderLayout.SOUTH);
        filtre.setSelectedItem(StatutBoutique.EN_ATTENTE);
        filtre.addActionListener(e -> actualiser());
    }

    @Override
    public void actualiser() {
        StatutBoutique statut = (StatutBoutique) filtre.getSelectedItem();
        Taches.lancer(this, () -> services().boutiques.listerParStatut(moi(), statut), modele::setDonnees);
    }

    private Boutique choisie() {
        Boutique b = modele.selection(table);
        if (b == null) {
            Messages.info(this, "Sélectionnez une boutique.");
        }
        return b;
    }

    private void valider() {
        Boutique b = choisie();
        if (b != null) {
            Taches.lancer(this, () -> services().boutiques.valider(moi(), b.getId()), r -> actualiser());
        }
    }

    private void suspendre() {
        Boutique b = choisie();
        if (b != null && Messages.confirmer(this, "Suspendre la boutique « " + b.getNom()
                + " » ? Toutes ses offres seront désactivées.")) {
            Taches.lancer(this, () -> services().boutiques.suspendre(moi(), b.getId()), r -> actualiser());
        }
    }

    private void reactiver() {
        Boutique b = choisie();
        if (b != null) {
            Taches.lancer(this, () -> services().boutiques.reactiver(moi(), b.getId()), r -> actualiser());
        }
    }
}
