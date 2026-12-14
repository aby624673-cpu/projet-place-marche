package com.placemarche.ui;

import com.placemarche.util.Formats;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.GridLayout;

/** EF-31 : boutiques à valider et commissions perçues. */
public class TableauBordAdminVue extends Vue {

    private final JLabel boutiques = new JLabel("—");
    private final JLabel total = new JLabel("—");
    private final JLabel mois = new JLabel("—");

    public TableauBordAdminVue(FenetrePrincipale fenetre) {
        super(fenetre);
        add(Theme.titre("Tableau de bord administrateur"), BorderLayout.NORTH);
        JPanel cartes = new JPanel(new GridLayout(1, 3, 12, 0));
        cartes.setOpaque(false);
        cartes.add(Theme.carte("Boutiques à valider", boutiques));
        cartes.add(Theme.carte("Commissions perçues (total)", total));
        cartes.add(Theme.carte("Commissions du mois", mois));
        JPanel centre = new JPanel(new BorderLayout(0, 12));
        centre.setOpaque(false);
        centre.add(cartes, BorderLayout.NORTH);
        JButton aller = Theme.boutonPrincipal("Modérer les boutiques", () -> fenetre.afficher("boutiques"));
        centre.add(Theme.barre(aller), BorderLayout.CENTER);
        add(centre, BorderLayout.CENTER);
    }

    @Override
    public void actualiser() {
        Taches.lancer(this, () -> services().releves.tableauBordAdmin(moi()), t -> {
            boutiques.setText(String.valueOf(t.boutiquesAValider()));
            total.setText(Formats.montant(t.commissionsPercues()));
            mois.setText(Formats.montant(t.commissionsDuMois()));
        });
    }
}
