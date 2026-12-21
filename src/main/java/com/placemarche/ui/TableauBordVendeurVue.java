package com.placemarche.ui;

import com.placemarche.modele.AlerteExpiration;
import com.placemarche.modele.Offre;
import com.placemarche.modele.OffreProduit;
import com.placemarche.util.Formats;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** EF-31 : tableau de bord du vendeur : commandes à traiter, chiffre d'affaires, stock bas et produits expirés. */
public class TableauBordVendeurVue extends Vue {

    private final SelecteurBoutique boutique = new SelecteurBoutique();
    private final JLabel aTraiter = new JLabel("—");
    private final JLabel chiffre = new JLabel("—");
    private final JLabel seuil = new JLabel("—");
    private final JLabel expires = new JLabel("—");

    // bandeau d'alerte d'expiration
    private final JPanel bandeau = new JPanel(new BorderLayout(12, 0));
    private final JLabel messageBandeau = new JLabel(" ");
    private final JButton retirer = Theme.boutonPrincipal("Retirer de la vente les produits expirés", this::retirerExpires);

    private final ModeleTableau<Offre> stockBas = new ModeleTableau<>(
            ModeleTableau.<Offre>texte("Offre n°", o -> String.valueOf(o.getId())),
            ModeleTableau.<Offre>texte("État", o -> o.getEtat().name().toLowerCase()),
            ModeleTableau.<Offre>entier("Stock disponible", Offre::stockDisponible),
            ModeleTableau.<Offre>entier("Seuil d'alerte", Offre::getSeuilAlerte));
    private final JTable tableStock = ModeleTableau.table(stockBas);

    private final ModeleTableau<OffreProduit> surveillance = new ModeleTableau<>(
            ModeleTableau.<OffreProduit>texte("Produit", OffreProduit::produitNom),
            ModeleTableau.<OffreProduit>texte("Situation", TableauBordVendeurVue::situation),
            new ModeleTableau.Colonne<OffreProduit>("Date d'expiration", LocalDate.class,
                    o -> o.offre().getDateExpiration()),
            ModeleTableau.<OffreProduit>entier("Stock", o -> o.offre().getStockPhysique()));
    private final JTable tableExpiration = ModeleTableau.table(surveillance);

    public TableauBordVendeurVue(FenetrePrincipale fenetre) {
        super(fenetre);
        JPanel haut = new JPanel();
        haut.setOpaque(false);
        haut.setLayout(new BoxLayout(haut, BoxLayout.Y_AXIS));
        JPanel titre = new JPanel(new BorderLayout());
        titre.setOpaque(false);
        titre.add(Theme.titre("Tableau de bord vendeur"), BorderLayout.NORTH);
        titre.add(Theme.barre(new JLabel("Boutique"), boutique), BorderLayout.CENTER);
        haut.add(titre);

        bandeau.setBackground(new Color(0xFD, 0xEC, 0xC8));
        bandeau.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.OR, 2),
                BorderFactory.createEmptyBorder(10, 14, 10, 14)));
        messageBandeau.setFont(Theme.police(java.awt.Font.BOLD, 14f));
        bandeau.add(messageBandeau, BorderLayout.CENTER);
        bandeau.add(retirer, BorderLayout.EAST);
        bandeau.setVisible(false);
        JPanel bande = new JPanel(new BorderLayout());
        bande.setOpaque(false);
        bande.setBorder(BorderFactory.createEmptyBorder(6, 0, 10, 0));
        bande.add(bandeau, BorderLayout.CENTER);
        haut.add(bande);

        JPanel cartes = new JPanel(new GridLayout(1, 4, 12, 0));
        cartes.setOpaque(false);
        cartes.add(Theme.carte("Sous-commandes à traiter", aTraiter));
        cartes.add(Theme.carte("Chiffre d'affaires du mois", chiffre));
        cartes.add(Theme.carte("Offres sous le seuil d'alerte", seuil));
        cartes.add(Theme.carte("Produits expirés ou bientôt expirés", expires));
        haut.add(cartes);
        add(haut, BorderLayout.NORTH);

        JPanel centre = new JPanel(new GridLayout(2, 1, 0, 10));
        centre.setOpaque(false);
        centre.add(section("Offres à réapprovisionner", tableStock));
        centre.add(section("Produits à date d'expiration (expirés ou dans les 7 jours)", tableExpiration));
        add(centre, BorderLayout.CENTER);
        boutique.addActionListener(e -> charger());
    }

    private static JPanel section(String titre, JTable table) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setOpaque(false);
        p.add(Theme.sousTitre(titre), BorderLayout.NORTH);
        p.add(new JScrollPane(table), BorderLayout.CENTER);
        return p;
    }

    private static String situation(OffreProduit o) {
        LocalDate date = o.offre().getDateExpiration();
        if (date == null) {
            return "";
        }
        long jours = ChronoUnit.DAYS.between(date, LocalDate.now());
        if (o.offre().isExpiree()) {
            return jours <= 0 ? "Expire aujourd'hui : plus en vente" : "Expiré depuis " + jours + " jour(s)";
        }
        return "Expire dans " + (-jours) + " jour(s)";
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
            expires.setText("—");
            stockBas.setDonnees(List.of());
            surveillance.setDonnees(List.of());
            bandeau.setVisible(false);
            return;
        }
        long id = boutique.courante().getId();
        Taches.lancer(this, () -> services().releves.tableauBordVendeur(moi(), id), t -> {
            aTraiter.setText(String.valueOf(t.sousCommandesATraiter()));
            chiffre.setText(Formats.montant(t.caDuMois()));
            seuil.setText(String.valueOf(t.offresSousSeuil().size()));
            stockBas.setDonnees(t.offresSousSeuil());
            AlerteExpiration a = t.expiration();
            List<OffreProduit> toutes = new ArrayList<>(a.expirees());
            toutes.addAll(a.bientotExpirees());
            surveillance.setDonnees(toutes);
            expires.setText(String.valueOf(toutes.size()));
            afficherBandeau(a);
        });
    }

    private void afficherBandeau(AlerteExpiration a) {
        if (a.estVide()) {
            bandeau.setVisible(false);
            return;
        }
        StringBuilder sb = new StringBuilder("<html>⚠ ");
        if (!a.expirees().isEmpty()) {
            sb.append(a.expirees().size()).append(" produit(s) ont atteint leur date d'expiration : ils ne sont plus "
                    + "visibles par les clients. ");
        }
        if (!a.bientotExpirees().isEmpty()) {
            sb.append(a.bientotExpirees().size()).append(" produit(s) expirent dans les 7 jours.");
        }
        sb.append("</html>");
        messageBandeau.setText(sb.toString());
        retirer.setVisible(!a.expirees().isEmpty());
        bandeau.setVisible(true);
    }

    private void retirerExpires() {
        if (boutique.courante() == null) {
            return;
        }
        long id = boutique.courante().getId();
        if (Messages.confirmer(this, "Retirer de la vente toutes les offres expirées de cette boutique ?\n"
                + "(Vous pourrez les remettre en vente en changeant leur date d'expiration.)")) {
            Taches.lancer(this, () -> services().offres.desactiverOffresExpirees(moi(), id), n -> {
                Messages.info(this, n + " offre(s) retirée(s) de la vente.");
                charger();
            });
        }
    }
}
