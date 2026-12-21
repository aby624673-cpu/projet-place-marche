package com.placemarche.ui;

import com.placemarche.modele.Categorie;
import com.placemarche.modele.CritereRecherche;
import com.placemarche.modele.EtatOffre;
import com.placemarche.modele.MouvementStock;
import com.placemarche.modele.OffreProduit;
import com.placemarche.modele.ProduitResume;
import com.placemarche.modele.ValidationException;
import com.placemarche.util.Formats;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** EF-06, 07, 08, 13 : produits, offres, prix, activation et stock du vendeur. */
public class VueOffres extends Vue {

    private final SelecteurBoutique boutique = new SelecteurBoutique();
    private final ModeleTableau<OffreProduit> modele = new ModeleTableau<>(
            ModeleTableau.<OffreProduit>texte("Produit", OffreProduit::produitNom),
            ModeleTableau.<OffreProduit>texte("État", o -> o.offre().getEtat().name().toLowerCase()),
            ModeleTableau.<OffreProduit>montant("Prix", o -> o.offre().getPrix()),
            ModeleTableau.<OffreProduit>entier("Stock physique", o -> o.offre().getStockPhysique()),
            ModeleTableau.<OffreProduit>entier("Réservé", o -> o.offre().getStockReserve()),
            ModeleTableau.<OffreProduit>entier("Disponible", o -> o.offre().stockDisponible()),
            ModeleTableau.<OffreProduit>entier("Seuil d'alerte", o -> o.offre().getSeuilAlerte()),
            new ModeleTableau.Colonne<OffreProduit>("Expire le", java.time.LocalDate.class,
                    o -> o.offre().getDateExpiration()),
            ModeleTableau.<OffreProduit>texte("Active", o -> !o.offre().isActif() ? "Non"
                    : o.offre().isExpiree() ? "Expirée" : "Oui"));
    private final JTable table = ModeleTableau.table(modele);

    public VueOffres(FenetrePrincipale fenetre) {
        super(fenetre);
        JPanel haut = new JPanel(new BorderLayout());
        haut.setOpaque(false);
        haut.add(Theme.titre("Mes offres et mon stock"), BorderLayout.NORTH);
        haut.add(Theme.barre(new JLabel("Boutique"), boutique, Theme.boutonPrincipal("Nouveau produit",
                this::nouveauProduit), Theme.bouton("Vendre un produit existant", this::produitExistant)),
                BorderLayout.CENTER);
        add(haut, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(Theme.barre(Theme.boutonPrincipal("Modifier le produit / l'offre", this::modifier),
                Theme.bouton("Modifier le prix", this::prix), Theme.bouton("Activer / désactiver", this::basculer),
                Theme.bouton("Ajuster le stock", this::stock), Theme.bouton("Historique du stock", this::historique)),
                BorderLayout.SOUTH);
        boutique.addActionListener(e -> charger());
    }

    @Override
    public void actualiser() {
        boutique.charger(this, this::charger);
    }

    private void charger() {
        if (boutique.courante() == null) {
            modele.setDonnees(List.of());
            return;
        }
        long id = boutique.courante().getId();
        Taches.lancer(this, () -> services().consultation.mesOffres(moi(), id, 1, 50), modele::setDonnees);
    }

    private OffreProduit choisie() {
        OffreProduit o = modele.selection(table);
        if (o == null) {
            Messages.info(this, "Sélectionnez une offre dans le tableau.");
        }
        return o;
    }

    private boolean boutiqueChoisie() {
        if (boutique.courante() == null) {
            Messages.info(this, "Vous n'avez pas encore de boutique validée.");
            return false;
        }
        return true;
    }

    private void prix() {
        OffreProduit o = choisie();
        if (o == null) {
            return;
        }
        String saisie = JOptionPane.showInputDialog(this, "Nouveau prix de « " + o.produitNom() + " » (FCFA) :",
                o.offre().getPrix().toPlainString());
        if (saisie == null) {
            return;
        }
        try {
            BigDecimal p = Formats.lireMontant(saisie);
            Taches.lancer(this, () -> services().offres.modifierPrix(moi(), o.offre().getId(), p), r -> charger());
        } catch (NumberFormatException e) {
            Messages.info(this, "Le prix doit être un nombre (ex. 12500).");
        }
    }

    private void basculer() {
        OffreProduit o = choisie();
        if (o == null) {
            return;
        }
        Taches.lancer(this, () -> o.offre().isActif() ? services().offres.desactiver(moi(), o.offre().getId())
                : services().offres.activer(moi(), o.offre().getId()), r -> charger());
    }

    private void stock() {
        OffreProduit o = choisie();
        if (o == null) {
            return;
        }
        JComboBox<String> action = new JComboBox<>(new String[]{"Entrée (réapprovisionnement)", "Sortie",
                "Ajuster le stock à"});
        JSpinner quantite = new JSpinner(new SpinnerNumberModel(1, 0, 1_000_000, 1));
        JTextField commentaire = new JTextField(20);
        Formulaire f = new Formulaire();
        f.ajouter("Opération", action);
        f.ajouter("Quantité", quantite);
        f.ajouter("Commentaire", commentaire);
        if (JOptionPane.showConfirmDialog(this, f, "Stock de « " + o.produitNom() + " » (physique : "
                + o.offre().getStockPhysique() + ")", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            return;
        }
        int q = (Integer) quantite.getValue();
        int choix = action.getSelectedIndex();
        Taches.lancer(this, () -> switch (choix) {
            case 0 -> services().stocks.entree(moi(), o.offre().getId(), q, commentaire.getText());
            case 1 -> services().stocks.sortie(moi(), o.offre().getId(), q, commentaire.getText());
            default -> services().stocks.ajusterA(moi(), o.offre().getId(), q, commentaire.getText());
        }, r -> charger());
    }

    private void historique() {
        OffreProduit o = choisie();
        if (o == null) {
            return;
        }
        Taches.lancer(this, () -> services().stocks.historique(moi(), o.offre().getId(), 1, 50), liste -> {
            ModeleTableau<MouvementStock> m = new ModeleTableau<>(
                    ModeleTableau.<MouvementStock>dateHeure("Date", MouvementStock::getDate),
                    ModeleTableau.<MouvementStock>texte("Type", s -> s.getType().name().toLowerCase()),
                    ModeleTableau.<MouvementStock>entier("Quantité", MouvementStock::getQuantite),
                    ModeleTableau.<MouvementStock>texte("Commentaire", s -> s.getCommentaire() == null ? ""
                            : s.getCommentaire()));
            m.setDonnees(liste);
            JScrollPane defilement = new JScrollPane(ModeleTableau.table(m));
            defilement.setPreferredSize(new java.awt.Dimension(640, 320));
            JOptionPane.showMessageDialog(this, defilement, "Historique du stock — " + o.produitNom(),
                    JOptionPane.PLAIN_MESSAGE);
        });
    }

    private static java.time.LocalDate lireDateFacultative(String texte) {
        return texte == null || texte.isBlank() ? null : Formats.lireDate(texte);
    }

    /** Lit « nom=valeur; nom=valeur » ; renvoie null (et affiche l'erreur) si le format est incorrect. */
    private static Map<String, String> lireAttributs(String texte, Formulaire formulaire, String libelle) {
        Map<String, String> attributs = new LinkedHashMap<>();
        for (String morceau : texte.split(";")) {
            if (morceau.isBlank()) {
                continue;
            }
            String[] kv = morceau.split("=", 2);
            if (kv.length != 2 || kv[0].isBlank() || kv[1].isBlank()) {
                formulaire.erreurSur(libelle, "Format attendu : nom=valeur; nom=valeur");
                return null;
            }
            attributs.put(kv[0].trim(), kv[1].trim());
        }
        return attributs;
    }

    // ------------------------------------------------------------------ modification d'une offre et de son produit

    private void modifier() {
        OffreProduit o = choisie();
        if (o == null) {
            return;
        }
        long produitId = o.offre().getProduitId();
        Taches.lancer(this, () -> new Object[]{services().recherche.fiche(produitId),
                services().produits.peutModifierFiche(moi(), produitId), services().recherche.categories()},
                r -> {
                    @SuppressWarnings("unchecked")
                    List<Categorie> categories = (List<Categorie>) r[2];
                    new DialogueModification(o, (com.placemarche.modele.FicheProduit) r[0], (Boolean) r[1], categories)
                            .setVisible(true);
                });
    }

    /** Modifier le nom, la description, la marque, la catégorie, les attributs, le prix, le stock, l'expiration. */
    private class DialogueModification extends JDialog {
        private final OffreProduit offreProduit;
        private final boolean ficheModifiable;
        private final JComboBox<ItemCategorie> categorie = new JComboBox<>();
        private final JTextField nom = new JTextField(26);
        private final JTextArea description = new JTextArea(3, 26);
        private final JTextField marque = new JTextField(26);
        private final JTextField attributs = new JTextField(26);
        private final JTextField prix = new JTextField(12);
        private final JSpinner stock = new JSpinner(new SpinnerNumberModel(0, 0, 1_000_000, 1));
        private final JSpinner seuil = new JSpinner(new SpinnerNumberModel(0, 0, 1_000_000, 1));
        private final JTextField expiration = new JTextField(12);
        private final Formulaire formulaire = new Formulaire();

        DialogueModification(OffreProduit offreProduit, com.placemarche.modele.FicheProduit fiche,
                             boolean ficheModifiable, List<Categorie> categories) {
            super(fenetre, "Modifier « " + offreProduit.produitNom() + " »", true);
            this.offreProduit = offreProduit;
            this.ficheModifiable = ficheModifiable;
            var produit = fiche.produit();

            List<ItemCategorie> items = new ArrayList<>();
            empiler(categories, null, 0, items);
            for (ItemCategorie i : items) {
                categorie.addItem(i);
                if (i.categorie.getId() == produit.getCategorieId()) {
                    categorie.setSelectedItem(i);
                }
            }
            nom.setText(produit.getNom());
            description.setLineWrap(true);
            description.setText(produit.getDescription() == null ? "" : produit.getDescription());
            marque.setText(produit.getMarque() == null ? "" : produit.getMarque());
            StringBuilder sb = new StringBuilder();
            for (var a : fiche.attributs()) {
                sb.append(sb.length() == 0 ? "" : "; ").append(a.getNom()).append('=').append(a.getValeur());
            }
            attributs.setText(sb.toString());
            prix.setText(offreProduit.offre().getPrix().stripTrailingZeros().toPlainString());
            stock.setValue(offreProduit.offre().getStockPhysique());
            seuil.setValue(offreProduit.offre().getSeuilAlerte());
            expiration.setText(offreProduit.offre().getDateExpiration() == null ? ""
                    : Formats.date(offreProduit.offre().getDateExpiration()));

            formulaire.ajouter("Catégorie", categorie);
            formulaire.ajouter("Nom du produit", nom);
            formulaire.ajouter("Description", new JScrollPane(description));
            formulaire.ajouter("Marque", marque);
            formulaire.ajouter("Attributs", attributs);
            formulaire.ajouter("Prix (FCFA)", prix);
            formulaire.ajouter("Quantité en stock", stock);
            formulaire.ajouter("Seuil d'alerte", seuil);
            formulaire.ajouter("Date d'expiration (jj/mm/aaaa, facultatif)", expiration);
            formulaire.ajouterLigne(Theme.boutonPrincipal("Enregistrer les modifications", this::valider));

            JPanel corps = new JPanel(new BorderLayout(0, 8));
            corps.setBorder(Theme.marge(14));
            if (!ficheModifiable) {
                for (java.awt.Component c : new java.awt.Component[]{categorie, nom, description, marque, attributs}) {
                    c.setEnabled(false);
                }
                JLabel note = new JLabel("<html><b>Fiche produit partagée :</b> ce produit est aussi vendu par d'autres vendeurs, "
                        + "seule l'administration peut changer son nom, sa description, sa marque ou ses attributs. "
                        + "Votre prix, votre stock et votre date d'expiration restent modifiables.</html>");
                note.setForeground(Theme.GRIS_TEXTE);
                corps.add(note, BorderLayout.NORTH);
            }
            corps.add(formulaire, BorderLayout.CENTER);
            corps.add(new JLabel("Attributs : « couleur=rouge; taille=M ». Vider la date d'expiration = produit non périssable."),
                    BorderLayout.SOUTH);
            setContentPane(corps);
            pack();
            setLocationRelativeTo(fenetre);
        }

        private void valider() {
            formulaire.effacerErreurs();
            BigDecimal nouveauPrix;
            try {
                nouveauPrix = Formats.lireMontant(prix.getText());
            } catch (NumberFormatException e) {
                formulaire.erreurSur("Prix (FCFA)", "Le prix doit être un nombre (ex. 12500).");
                return;
            }
            java.time.LocalDate dateExpiration;
            try {
                dateExpiration = lireDateFacultative(expiration.getText());
            } catch (java.time.format.DateTimeParseException e) {
                formulaire.erreurSur("Date d'expiration (jj/mm/aaaa, facultatif)", "Date attendue au format jj/mm/aaaa.");
                return;
            }
            Map<String, String> attrs = lireAttributs(attributs.getText(), formulaire, "Attributs");
            if (attrs == null) {
                return;
            }
            ItemCategorie choix = (ItemCategorie) categorie.getSelectedItem();
            long offreId = offreProduit.offre().getId();
            long produitId = offreProduit.offre().getProduitId();
            int nouveauStock = (Integer) stock.getValue();
            int ancienStock = offreProduit.offre().getStockPhysique();
            int nouveauSeuil = (Integer) seuil.getValue();
            Taches.lancer(this, () -> {
                if (ficheModifiable && choix != null) {
                    services().produits.modifier(moi(), produitId, choix.categorie.getId(), nom.getText(),
                            description.getText(), marque.getText(), attrs);
                }
                services().offres.modifierDetails(moi(), offreId, nouveauPrix, nouveauSeuil, dateExpiration);
                if (nouveauStock != ancienStock) {
                    services().stocks.ajusterA(moi(), offreId, nouveauStock, "Modification depuis l'écran Mes offres");
                }
                return Boolean.TRUE;
            }, ok -> {
                dispose();
                charger();
            }, erreur -> {
                formulaire.signaler(this, erreur);
                charger();          // une partie des modifications a pu être enregistrée : on rafraîchit
            });
        }
    }

    // ------------------------------------------------------------------ création

    private void nouveauProduit() {
        if (boutiqueChoisie()) {
            new DialogueNouveauProduit().setVisible(true);
        }
    }

    private void produitExistant() {
        if (boutiqueChoisie()) {
            new DialogueOffreExistante().setVisible(true);
        }
    }

    private static final class ItemCategorie {
        final Categorie categorie;
        final int niveau;

        ItemCategorie(Categorie categorie, int niveau) {
            this.categorie = categorie;
            this.niveau = niveau;
        }

        @Override
        public String toString() {
            return "    ".repeat(niveau) + categorie.getNom();
        }
    }

    private void empiler(List<Categorie> toutes, Long parent, int niveau, List<ItemCategorie> sortie) {
        for (Categorie c : toutes) {
            if (java.util.Objects.equals(c.getParentId(), parent)) {
                sortie.add(new ItemCategorie(c, niveau));
                empiler(toutes, c.getId(), niveau + 1, sortie);
            }
        }
    }

    /** EF-06 + EF-07 : crée la fiche produit puis publie la première offre. */
    private class DialogueNouveauProduit extends JDialog {
        private final JComboBox<ItemCategorie> categorie = new JComboBox<>();
        private final JTextField nom = new JTextField(24);
        private final JTextArea description = new JTextArea(3, 24);
        private final JTextField marque = new JTextField(24);
        private final JTextField attributs = new JTextField(24);
        private final JComboBox<EtatOffre> etat = new JComboBox<>(EtatOffre.values());
        private final JTextField prix = new JTextField(10);
        private final JSpinner stock = new JSpinner(new SpinnerNumberModel(10, 0, 1_000_000, 1));
        private final JSpinner seuil = new JSpinner(new SpinnerNumberModel(5, 0, 1_000_000, 1));
        private final JTextField expiration = new JTextField(10);
        private final Formulaire formulaire = new Formulaire();

        DialogueNouveauProduit() {
            super(fenetre, "Nouveau produit", true);
            formulaire.ajouter("Catégorie", categorie);
            formulaire.ajouter("Nom du produit", nom);
            description.setLineWrap(true);
            formulaire.ajouter("Description", new JScrollPane(description));
            formulaire.ajouter("Marque", marque);
            formulaire.ajouter("Attributs", attributs);
            formulaire.ajouter("État de l'offre", etat);
            formulaire.ajouter("Prix (FCFA)", prix);
            formulaire.ajouter("Stock initial", stock);
            formulaire.ajouter("Seuil d'alerte", seuil);
            formulaire.ajouter("Date d'expiration (jj/mm/aaaa, facultatif)", expiration);
            formulaire.ajouterLigne(Theme.boutonPrincipal("Créer le produit et publier l'offre", this::valider));
            JPanel corps = new JPanel(new BorderLayout());
            corps.setBorder(Theme.marge(14));
            corps.add(formulaire, BorderLayout.CENTER);
            corps.add(new JLabel("Attributs : « couleur=rouge; taille=M; matière=coton »"), BorderLayout.SOUTH);
            setContentPane(corps);
            pack();
            setLocationRelativeTo(fenetre);
            Taches.lancer(this, () -> services().recherche.categories(), toutes -> {
                List<ItemCategorie> items = new ArrayList<>();
                empiler(toutes, null, 0, items);
                for (ItemCategorie i : items) {
                    categorie.addItem(i);
                }
            });
        }

        private void valider() {
            formulaire.effacerErreurs();
            ItemCategorie c = (ItemCategorie) categorie.getSelectedItem();
            if (c == null) {
                formulaire.erreurSur("Catégorie", "Choisissez une catégorie.");
                return;
            }
            BigDecimal p;
            try {
                p = Formats.lireMontant(prix.getText());
            } catch (NumberFormatException e) {
                formulaire.erreurSur("Prix (FCFA)", "Le prix doit être un nombre (ex. 12500).");
                return;
            }
            Map<String, String> attrs = new LinkedHashMap<>();
            for (String morceau : attributs.getText().split(";")) {
                if (morceau.isBlank()) {
                    continue;
                }
                String[] kv = morceau.split("=", 2);
                if (kv.length != 2 || kv[0].isBlank() || kv[1].isBlank()) {
                    formulaire.erreurSur("Attributs", "Format attendu : nom=valeur; nom=valeur");
                    return;
                }
                attrs.put(kv[0].trim(), kv[1].trim());
            }
            java.time.LocalDate dateExpiration;
            try {
                dateExpiration = lireDateFacultative(expiration.getText());
            } catch (java.time.format.DateTimeParseException e) {
                formulaire.erreurSur("Date d'expiration (jj/mm/aaaa, facultatif)", "Date attendue au format jj/mm/aaaa.");
                return;
            }
            long boutiqueId = boutique.courante().getId();
            BigDecimal prixFinal = p;
            Taches.lancer(this, () -> {
                var produit = services().produits.creer(moi(), c.categorie.getId(), nom.getText(),
                        description.getText(), marque.getText(), attrs);
                return services().offres.publier(moi(), boutiqueId, produit.getId(), (EtatOffre) etat.getSelectedItem(),
                        prixFinal, (Integer) stock.getValue(), (Integer) seuil.getValue(), dateExpiration);
            }, offre -> {
                dispose();
                charger();
            }, erreur -> formulaire.signaler(this, erreur));
        }
    }

    /** EF-07 : un même produit vendu par plusieurs vendeurs. */
    private class DialogueOffreExistante extends JDialog {
        private final JTextField recherche = new JTextField(20);
        private final ModeleTableau<ProduitResume> resultats = new ModeleTableau<>(
                ModeleTableau.<ProduitResume>texte("Produit", ProduitResume::nom),
                ModeleTableau.<ProduitResume>texte("Marque", p -> p.marque() == null ? "" : p.marque()));
        private final JTable tableResultats = ModeleTableau.table(resultats);
        private final JComboBox<EtatOffre> etat = new JComboBox<>(EtatOffre.values());
        private final JTextField prix = new JTextField(10);
        private final JSpinner stock = new JSpinner(new SpinnerNumberModel(10, 0, 1_000_000, 1));
        private final JSpinner seuil = new JSpinner(new SpinnerNumberModel(5, 0, 1_000_000, 1));
        private final JTextField expiration = new JTextField(10);
        private final Formulaire formulaire = new Formulaire();

        DialogueOffreExistante() {
            super(fenetre, "Vendre un produit existant", true);
            JPanel haut = new JPanel(new BorderLayout());
            haut.add(Theme.barre(new JLabel("Rechercher"), recherche, Theme.bouton("Chercher", this::chercher)),
                    BorderLayout.NORTH);
            JScrollPane liste = new JScrollPane(tableResultats);
            liste.setPreferredSize(new java.awt.Dimension(460, 160));
            haut.add(liste, BorderLayout.CENTER);
            formulaire.ajouter("État de l'offre", etat);
            formulaire.ajouter("Prix (FCFA)", prix);
            formulaire.ajouter("Stock initial", stock);
            formulaire.ajouter("Seuil d'alerte", seuil);
            formulaire.ajouter("Date d'expiration (jj/mm/aaaa, facultatif)", expiration);
            formulaire.ajouterLigne(Theme.boutonPrincipal("Publier mon offre", this::valider));
            JPanel corps = new JPanel(new BorderLayout(6, 6));
            corps.setBorder(Theme.marge(14));
            corps.add(haut, BorderLayout.CENTER);
            corps.add(formulaire, BorderLayout.SOUTH);
            setContentPane(corps);
            pack();
            setLocationRelativeTo(fenetre);
            recherche.addActionListener(e -> chercher());
        }

        private void chercher() {
            CritereRecherche c = new CritereRecherche().texte(recherche.getText()).taille(20);
            Taches.lancer(this, () -> services().recherche.rechercher(c), r -> resultats.setDonnees(r.produits()));
        }

        private void valider() {
            formulaire.effacerErreurs();
            ProduitResume produit = resultats.selection(tableResultats);
            if (produit == null) {
                Messages.info(this, "Choisissez d'abord un produit dans la liste.");
                return;
            }
            BigDecimal p;
            try {
                p = Formats.lireMontant(prix.getText());
            } catch (NumberFormatException e) {
                formulaire.erreurSur("Prix (FCFA)", "Le prix doit être un nombre (ex. 12500).");
                return;
            }
            java.time.LocalDate dateExpiration;
            try {
                dateExpiration = lireDateFacultative(expiration.getText());
            } catch (java.time.format.DateTimeParseException e) {
                formulaire.erreurSur("Date d'expiration (jj/mm/aaaa, facultatif)", "Date attendue au format jj/mm/aaaa.");
                return;
            }
            long boutiqueId = boutique.courante().getId();
            Taches.lancer(this, () -> services().offres.publier(moi(), boutiqueId, produit.produitId(),
                    (EtatOffre) etat.getSelectedItem(), p, (Integer) stock.getValue(), (Integer) seuil.getValue(),
                    dateExpiration),
                    offre -> {
                        dispose();
                        charger();
                    }, erreur -> formulaire.signaler(this, erreur));
        }
    }
}
