package com.placemarche.ui;

import com.placemarche.modele.LigneReleve;
import com.placemarche.modele.ReleveVendeur;
import com.placemarche.ui.impression.ApercuImpression;
import com.placemarche.ui.impression.Documents;
import com.placemarche.util.Formats;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/** EF-23 : relevé vendeur par période (CA brut, commissions, net à reverser), imprimable. */
public class VueReleve extends Vue {

    private final SelecteurBoutique boutique = new SelecteurBoutique();
    private final JTextField du = new JTextField(Formats.date(LocalDate.now().withDayOfMonth(1)), 9);
    private final JTextField au = new JTextField(Formats.date(LocalDate.now()), 9);
    private final JLabel message = Theme.erreur();
    private final JLabel brut = new JLabel("—");
    private final JLabel commissions = new JLabel("—");
    private final JLabel net = new JLabel("—");
    private final ModeleTableau<LigneReleve> modele = new ModeleTableau<>(
            ModeleTableau.<LigneReleve>dateHeure("Date", LigneReleve::date),
            ModeleTableau.<LigneReleve>texte("Commande", LigneReleve::numeroCommande),
            ModeleTableau.<LigneReleve>texte("Article", LigneReleve::produit),
            ModeleTableau.<LigneReleve>entier("Qté", LigneReleve::quantite),
            ModeleTableau.<LigneReleve>montant("Brut", LigneReleve::brut),
            ModeleTableau.<LigneReleve>montant("Commission", LigneReleve::commission),
            ModeleTableau.<LigneReleve>montant("Net", LigneReleve::net));
    private final JTable table = ModeleTableau.table(modele);
    private final JButton imprimer = Theme.boutonPrincipal("Imprimer le relevé", this::imprimer);
    private ReleveVendeur dernier;

    public VueReleve(FenetrePrincipale fenetre) {
        super(fenetre);
        JPanel haut = new JPanel(new BorderLayout());
        haut.setOpaque(false);
        haut.add(Theme.titre("Relevé vendeur"), BorderLayout.NORTH);
        haut.add(Theme.barre(new JLabel("Boutique"), boutique, new JLabel("Du (jj/mm/aaaa)"), du, new JLabel("au"),
                au, Theme.boutonPrincipal("Générer", this::generer)), BorderLayout.CENTER);
        haut.add(message, BorderLayout.SOUTH);
        add(haut, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel bas = new JPanel(new BorderLayout());
        bas.setOpaque(false);
        bas.add(Theme.barre(new JLabel("Brut :"), brut, new JLabel("   Commissions :"), commissions,
                new JLabel("   Net à reverser :"), net, imprimer), BorderLayout.CENTER);
        add(bas, BorderLayout.SOUTH);
        imprimer.setEnabled(false);
    }

    @Override
    public void actualiser() {
        boutique.charger(this, () -> { });
    }

    private void generer() {
        message.setText(" ");
        if (boutique.courante() == null) {
            message.setText("Vous n'avez pas encore de boutique validée.");
            return;
        }
        LocalDate debut;
        LocalDate fin;
        try {
            debut = Formats.lireDate(du.getText());
            fin = Formats.lireDate(au.getText());
        } catch (DateTimeParseException e) {
            message.setText("Dates attendues au format jj/mm/aaaa (ex. 01/12/2026).");
            return;
        }
        long id = boutique.courante().getId();
        Taches.lancer(this, () -> services().releves.releve(moi(), id, debut, fin), r -> {
            dernier = r;
            modele.setDonnees(r.lignes());
            brut.setText(Formats.montant(r.brut()));
            commissions.setText(Formats.montant(r.commissions()));
            net.setText(Formats.montant(r.net()));
            imprimer.setEnabled(true);
        }, erreur -> message.setText(Messages.texte(erreur)));
    }

    private void imprimer() {
        if (dernier != null) {
            ApercuImpression.afficher(this, Documents.releve(dernier));
        }
    }
}
