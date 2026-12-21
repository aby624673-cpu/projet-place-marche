package com.placemarche.ui;

import com.placemarche.modele.Avis;
import com.placemarche.modele.AttributProduit;
import com.placemarche.modele.FicheProduit;
import com.placemarche.modele.OffreVue;
import com.placemarche.util.Formats;

import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.List;

/** EF-07 : un produit, ses offres de plusieurs vendeurs, ses avis. */
public class DialogueProduit extends JDialog {

    private final FenetrePrincipale fenetre;
    private final ModeleTableau<OffreVue> modele = new ModeleTableau<>(
            ModeleTableau.<OffreVue>texte("Vendeur", OffreVue::boutiqueNom),
            ModeleTableau.<OffreVue>texte("État", o -> o.etat().name().toLowerCase()),
            ModeleTableau.<OffreVue>montant("Prix", OffreVue::prix),
            ModeleTableau.<OffreVue>entier("Disponible", OffreVue::stockDisponible),
            ModeleTableau.<OffreVue>texte("Note", o -> o.nbAvis() == 0 ? "—"
                    : String.format("%.1f (%d avis)", o.noteMoyenne(), o.nbAvis())));
    private final JTable table = ModeleTableau.table(modele);
    private final JSpinner quantite = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
    private final JTextArea avisZone = new JTextArea(6, 40);

    public DialogueProduit(FenetrePrincipale fenetre, FicheProduit fiche) {
        super(fenetre, fiche.produit().getNom(), true);
        this.fenetre = fenetre;
        JPanel haut = new JPanel(new BorderLayout(4, 4));
        haut.add(Theme.titre(fiche.produit().getNom()), BorderLayout.NORTH);
        StringBuilder sb = new StringBuilder();
        if (fiche.produit().getMarque() != null) {
            sb.append("Marque : ").append(fiche.produit().getMarque()).append("   ");
        }
        sb.append("Catégorie : ").append(fiche.categorieNom());
        sb.append(fiche.nbAvis() == 0 ? "   Aucun avis" : String.format("   Note : %.1f / 5 (%d avis)",
                fiche.noteMoyenne(), fiche.nbAvis()));
        JTextArea description = new JTextArea(sb + "\n\n" + (fiche.produit().getDescription() == null ? ""
                : fiche.produit().getDescription()) + attributs(fiche.attributs()));
        description.setEditable(false);
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        description.setRows(6);
        haut.add(new JScrollPane(description), BorderLayout.CENTER);

        modele.setDonnees(fiche.offres());
        JPanel milieu = new JPanel(new BorderLayout(4, 4));
        milieu.add(Theme.sousTitre("Offres des vendeurs"), BorderLayout.NORTH);
        milieu.add(new JScrollPane(table), BorderLayout.CENTER);
        milieu.add(Theme.barre(new JLabel("Quantité"), quantite,
                Theme.boutonPrincipal("Ajouter au panier", this::ajouter)), BorderLayout.SOUTH);

        avisZone.setEditable(false);
        avisZone.setLineWrap(true);
        avisZone.setWrapStyleWord(true);
        JPanel bas = new JPanel(new BorderLayout());
        bas.add(Theme.sousTitre("Avis des clients"), BorderLayout.NORTH);
        bas.add(new JScrollPane(avisZone), BorderLayout.CENTER);

        JPanel corps = new JPanel(new BorderLayout(8, 8));
        corps.setBorder(Theme.marge(14));
        corps.add(haut, BorderLayout.NORTH);
        corps.add(milieu, BorderLayout.CENTER);
        corps.add(bas, BorderLayout.SOUTH);
        setContentPane(corps);
        setPreferredSize(new Dimension(780, 700));
        pack();
        setLocationRelativeTo(fenetre);

        Taches.lancer(this, () -> Application.services().avis.avisDuProduit(fiche.produit().getId(), 1, 10),
                this::afficherAvis);
    }

    private static String attributs(List<AttributProduit> attributs) {
        if (attributs.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder("\n\nCaractéristiques :");
        for (AttributProduit a : attributs) {
            sb.append("\n  • ").append(a.getNom()).append(" : ").append(a.getValeur());
        }
        return sb.toString();
    }

    private void afficherAvis(List<Avis> avis) {
        if (avis.isEmpty()) {
            avisZone.setText("Aucun avis pour le moment.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (Avis a : avis) {
            sb.append("★".repeat(a.note())).append("☆".repeat(5 - a.note())).append("  ").append(a.auteur())
                    .append(" — ").append(Formats.date(a.dateAvis())).append('\n');
            if (a.commentaire() != null && !a.commentaire().isBlank()) {
                sb.append(a.commentaire()).append('\n');
            }
            sb.append('\n');
        }
        avisZone.setText(sb.toString());
        avisZone.setCaretPosition(0);
    }

    private void ajouter() {
        OffreVue offre = modele.selection(table);
        if (offre == null) {
            Messages.info(this, "Choisissez l'offre d'un vendeur dans le tableau.");
            return;
        }
        if (com.placemarche.service.Session.utilisateur() == null) {
            dispose();
            fenetre.demanderConnexion();
            return;
        }
        int q = (Integer) quantite.getValue();
        Taches.lancer(this, () -> Application.services().paniers.ajouter(
                com.placemarche.service.Session.utilisateur(), offre.offreId(), q), panier -> {
            Messages.info(this, "Article ajouté à votre panier.");
            dispose();
        });
    }
}
