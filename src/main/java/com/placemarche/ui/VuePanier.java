package com.placemarche.ui;

import com.placemarche.modele.Adresse;
import com.placemarche.modele.FicheProduit;
import com.placemarche.modele.LignePanier;
import com.placemarche.modele.OffreVue;
import com.placemarche.modele.Panier;
import com.placemarche.util.Formats;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** EF-16 / EF-17 : panier multi-vendeurs, puis création de la commande et paiement. */
public class VuePanier extends Vue {

    private record LigneAff(long offreId, String produit, String vendeur, BigDecimal prix, int quantite,
                            int disponible) {
        BigDecimal total() {
            return prix.multiply(BigDecimal.valueOf(quantite));
        }
    }

    private final ModeleTableau<LigneAff> modele = new ModeleTableau<>(
            ModeleTableau.<LigneAff>texte("Produit", LigneAff::produit),
            ModeleTableau.<LigneAff>texte("Vendeur", LigneAff::vendeur),
            ModeleTableau.<LigneAff>montant("Prix unitaire", LigneAff::prix),
            ModeleTableau.<LigneAff>entier("Quantité", LigneAff::quantite),
            ModeleTableau.<LigneAff>entier("Disponible", LigneAff::disponible),
            ModeleTableau.<LigneAff>montant("Total", LigneAff::total));
    private final JTable table = ModeleTableau.table(modele);
    private final JLabel total = new JLabel("Total : 0 FCFA");
    private final JComboBox<Adresse> adresses = new JComboBox<>();

    public VuePanier(FenetrePrincipale fenetre) {
        super(fenetre);
        add(Theme.titre("Mon panier"), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        adresses.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean s, boolean f) {
                Adresse a = (Adresse) v;
                return super.getListCellRendererComponent(l, a == null ? "(aucune adresse : ajoutez-en une)"
                        : a.getLibelle() + " — " + a.getRue() + ", " + a.getVille(), i, s, f);
            }
        });
        total.setFont(Theme.SOUS_TITRE);
        JPanel bas = new JPanel(new BorderLayout());
        bas.setOpaque(false);
        bas.add(Theme.barre(Theme.bouton("Modifier la quantité", this::modifier),
                Theme.bouton("Retirer", this::retirer), Theme.bouton("Vider le panier", this::vider)),
                BorderLayout.NORTH);
        bas.add(Theme.barre(new JLabel("Livrer à"), adresses, total,
                Theme.boutonPrincipal("Commander et payer", this::commander)), BorderLayout.SOUTH);
        add(bas, BorderLayout.SOUTH);
    }

    @Override
    public void actualiser() {
        Taches.lancer(this, () -> {
            Panier panier = services().paniers.consulter(moi());
            List<LigneAff> lignes = new ArrayList<>();
            for (LignePanier l : panier.getLignes()) {
                FicheProduit fiche = services().recherche.fiche(l.getOffre().getProduitId());
                String vendeur = "—";
                for (OffreVue o : fiche.offres()) {
                    if (o.offreId() == l.getOffreId()) {
                        vendeur = o.boutiqueNom();
                    }
                }
                lignes.add(new LigneAff(l.getOffreId(), fiche.produit().getNom(), vendeur, l.getOffre().getPrix(),
                        l.getQuantite(), l.getOffre().stockDisponible()));
            }
            return new Object[]{lignes, services().adresses.lister(moi())};
        }, resultat -> {
            @SuppressWarnings("unchecked")
            List<LigneAff> lignes = (List<LigneAff>) resultat[0];
            @SuppressWarnings("unchecked")
            List<Adresse> liste = (List<Adresse>) resultat[1];
            modele.setDonnees(lignes);
            BigDecimal somme = BigDecimal.ZERO;
            for (LigneAff l : lignes) {
                somme = somme.add(l.total());
            }
            total.setText("Total : " + Formats.montant(somme));
            adresses.removeAllItems();
            Adresse defaut = null;
            for (Adresse a : liste) {
                adresses.addItem(a);
                if (a.isParDefaut()) {
                    defaut = a;
                }
            }
            if (defaut != null) {
                adresses.setSelectedItem(defaut);
            }
        });
    }

    private void modifier() {
        LigneAff l = modele.selection(table);
        if (l == null) {
            Messages.info(this, "Sélectionnez une ligne du panier.");
            return;
        }
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(l.quantite(), 1, 999, 1));
        if (JOptionPane.showConfirmDialog(this, spinner, "Nouvelle quantité pour " + l.produit(),
                JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
            Taches.lancer(this, () -> services().paniers.modifierQuantite(moi(), l.offreId(),
                    (Integer) spinner.getValue()), p -> actualiser());
        }
    }

    private void retirer() {
        LigneAff l = modele.selection(table);
        if (l == null) {
            Messages.info(this, "Sélectionnez une ligne du panier.");
            return;
        }
        Taches.lancer(this, () -> services().paniers.retirer(moi(), l.offreId()), p -> actualiser());
    }

    private void vider() {
        if (Messages.confirmer(this, "Vider entièrement votre panier ?")) {
            Taches.lancer(this, () -> services().paniers.vider(moi()), p -> actualiser());
        }
    }

    private void commander() {
        Adresse adresse = (Adresse) adresses.getSelectedItem();
        if (adresse == null) {
            Messages.info(this, "Ajoutez d'abord une adresse de livraison (menu « Mes adresses »).");
            return;
        }
        Taches.lancer(this, () -> services().commandes.creerDepuisPanier(moi(), adresse.getId()), commande -> {
            actualiser();
            new DialoguePaiement(fenetre, commande, () -> fenetre.afficher("commandes")).setVisible(true);
        });
    }
}
