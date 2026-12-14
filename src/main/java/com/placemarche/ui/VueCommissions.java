package com.placemarche.ui;

import com.placemarche.modele.Boutique;
import com.placemarche.modele.StatutBoutique;
import com.placemarche.modele.ValidationException;
import com.placemarche.util.Formats;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.math.BigDecimal;

/** « Paramétrer les commissions » : taux par défaut et taux propre à un vendeur (RG-08). */
public class VueCommissions extends Vue {

    private final JTextField tauxDefaut = new JTextField(6);
    private final JTextField tauxBoutique = new JTextField(6);
    private final JLabel message = Theme.erreur();
    private final ModeleTableau<Boutique> modele = new ModeleTableau<>(
            ModeleTableau.<Boutique>texte("Boutique", Boutique::getNom),
            ModeleTableau.<Boutique>texte("Taux propre", b -> b.getTauxCommission() == null
                    ? "— (catégorie ou taux par défaut)" : Formats.pourcentage(b.getTauxCommission())));
    private final JTable table = ModeleTableau.table(modele);

    public VueCommissions(FenetrePrincipale fenetre) {
        super(fenetre);
        add(Theme.titre("Commissions de la plateforme"), BorderLayout.NORTH);
        JPanel haut = new JPanel(new BorderLayout());
        haut.setOpaque(false);
        haut.add(Theme.barre(new JLabel("Taux par défaut (%)"), tauxDefaut,
                Theme.boutonPrincipal("Enregistrer", this::enregistrerDefaut)), BorderLayout.NORTH);
        haut.add(new JLabel("<html>Ordre d'application : taux propre au vendeur, sinon taux de la catégorie, "
                + "sinon taux par défaut.</html>"), BorderLayout.CENTER);
        haut.add(message, BorderLayout.SOUTH);
        JPanel centre = new JPanel(new BorderLayout());
        centre.setOpaque(false);
        centre.add(haut, BorderLayout.NORTH);
        centre.add(new JScrollPane(table), BorderLayout.CENTER);
        centre.add(Theme.barre(new JLabel("Taux propre (%)"), tauxBoutique,
                Theme.boutonPrincipal("Appliquer à la boutique", () -> appliquer(false)),
                Theme.bouton("Retirer le taux propre", () -> appliquer(true))), BorderLayout.SOUTH);
        add(centre, BorderLayout.CENTER);
    }

    @Override
    public void actualiser() {
        message.setText(" ");
        Taches.lancer(this, () -> new Object[]{services().parametrage.tauxParDefaut(),
                services().boutiques.listerParStatut(moi(), StatutBoutique.VALIDEE)}, r -> {
            tauxDefaut.setText(((BigDecimal) r[0]).multiply(BigDecimal.valueOf(100)).stripTrailingZeros()
                    .toPlainString());
            @SuppressWarnings("unchecked")
            java.util.List<Boutique> boutiques = (java.util.List<Boutique>) r[1];
            modele.setDonnees(boutiques);
        });
    }

    private BigDecimal lire(JTextField champ) {
        try {
            return Formats.lireMontant(champ.getText()).divide(BigDecimal.valueOf(100));
        } catch (NumberFormatException e) {
            throw new ValidationException("taux", "Saisissez un pourcentage (ex. 10 ou 7,5).");
        }
    }

    private void enregistrerDefaut() {
        message.setText(" ");
        try {
            BigDecimal t = lire(tauxDefaut);
            Taches.lancer(this, () -> services().parametrage.definirTauxParDefaut(moi(), t),
                    r -> Messages.info(this, "Taux par défaut enregistré."),
                    erreur -> message.setText(Messages.texte(erreur)));
        } catch (ValidationException e) {
            message.setText(e.getMessage());
        }
    }

    private void appliquer(boolean retirer) {
        Boutique b = modele.selection(table);
        if (b == null) {
            Messages.info(this, "Sélectionnez une boutique.");
            return;
        }
        message.setText(" ");
        try {
            BigDecimal t = retirer ? null : lire(tauxBoutique);
            Taches.lancer(this, () -> services().parametrage.definirTauxBoutique(moi(), b.getId(), t),
                    r -> actualiser(), erreur -> message.setText(Messages.texte(erreur)));
        } catch (ValidationException e) {
            message.setText(e.getMessage());
        }
    }
}
