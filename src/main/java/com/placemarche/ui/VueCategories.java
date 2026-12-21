package com.placemarche.ui;

import com.placemarche.modele.Categorie;
import com.placemarche.modele.ValidationException;
import com.placemarche.util.Formats;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Component;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** EF-05 : arbre des catégories (catégorie parente, sous-catégories) et taux de commission par catégorie. */
public class VueCategories extends Vue {

    private record Ligne(Categorie categorie, int niveau) {
    }

    private final ModeleTableau<Ligne> modele = new ModeleTableau<>(
            ModeleTableau.<Ligne>texte("Catégorie", l -> "    ".repeat(l.niveau()) + l.categorie().getNom()),
            ModeleTableau.<Ligne>texte("Taux de commission", l -> l.categorie().getTauxCommission() == null
                    ? "(taux par défaut)" : Formats.pourcentage(l.categorie().getTauxCommission())));
    private final JTable table = ModeleTableau.table(modele);
    private final JTextField nom = new JTextField(20);
    private final JTextField taux = new JTextField(8);
    private final JComboBox<Ligne> parent = new JComboBox<>();
    private final Formulaire formulaire = new Formulaire();

    public VueCategories(FenetrePrincipale fenetre) {
        super(fenetre);
        add(Theme.titre("Catégories"), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        parent.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean s, boolean f) {
                Ligne ligne = (Ligne) v;
                return super.getListCellRendererComponent(l, ligne == null || ligne.categorie() == null
                        ? "(catégorie racine)" : "    ".repeat(ligne.niveau()) + ligne.categorie().getNom(), i, s, f);
            }
        });
        formulaire.ajouter("Nom", nom);
        formulaire.ajouter("Taux en % (vide = taux par défaut)", taux);
        formulaire.ajouter("Catégorie parente", parent);
        formulaire.ajouterLigne(Theme.boutonPrincipal("Ajouter", this::ajouter));
        formulaire.ajouterLigne(Theme.bouton("Modifier la sélection (nom, taux, parent)", this::modifier));
        formulaire.ajouterLigne(Theme.bouton("Supprimer la sélection", this::supprimer));
        JPanel droite = new JPanel(new BorderLayout());
        droite.setOpaque(false);
        droite.add(formulaire, BorderLayout.NORTH);
        add(droite, BorderLayout.EAST);
        table.getSelectionModel().addListSelectionListener(e -> {
            Ligne l = modele.selection(table);
            if (l != null && !e.getValueIsAdjusting()) {
                nom.setText(l.categorie().getNom());
                taux.setText(l.categorie().getTauxCommission() == null ? ""
                        : l.categorie().getTauxCommission().multiply(BigDecimal.valueOf(100)).stripTrailingZeros()
                        .toPlainString());
                // la catégorie parente actuelle est présélectionnée (on peut la changer puis « Modifier »)
                parent.setSelectedIndex(0);
                for (int i = 0; i < parent.getItemCount(); i++) {
                    Ligne candidate = parent.getItemAt(i);
                    if (candidate.categorie() != null
                            && java.util.Objects.equals(candidate.categorie().getId(), l.categorie().getParentId())) {
                        parent.setSelectedIndex(i);
                    }
                }
            }
        });
    }

    @Override
    public void actualiser() {
        Taches.lancer(this, () -> services().categories.toutes(), toutes -> {
            List<Ligne> lignes = new ArrayList<>();
            empiler(toutes, null, 0, lignes);
            modele.setDonnees(lignes);
            parent.removeAllItems();
            parent.addItem(new Ligne(null, 0));
            for (Ligne l : lignes) {
                parent.addItem(l);
            }
        });
    }

    private void empiler(List<Categorie> toutes, Long parentId, int niveau, List<Ligne> sortie) {
        for (Categorie c : toutes) {
            if (java.util.Objects.equals(c.getParentId(), parentId)) {
                sortie.add(new Ligne(c, niveau));
                empiler(toutes, c.getId(), niveau + 1, sortie);
            }
        }
    }

    private BigDecimal tauxSaisi() {
        if (taux.getText().isBlank()) {
            return null;
        }
        try {
            return Formats.lireMontant(taux.getText()).divide(BigDecimal.valueOf(100));
        } catch (NumberFormatException e) {
            throw new ValidationException("taux", "Saisissez un pourcentage (ex. 8 ou 7,5).");
        }
    }

    private void ajouter() {
        formulaire.effacerErreurs();
        Ligne p = (Ligne) parent.getSelectedItem();
        Long parentId = p == null || p.categorie() == null ? null : p.categorie().getId();
        try {
            BigDecimal t = tauxSaisi();
            Taches.lancer(this, () -> services().categories.creer(moi(), parentId, nom.getText(), t), c -> {
                nom.setText("");
                actualiser();
            }, erreur -> formulaire.signaler(this, erreur));
        } catch (ValidationException e) {
            formulaire.signaler(this, e);
        }
    }

    private void modifier() {
        Ligne l = modele.selection(table);
        if (l == null) {
            Messages.info(this, "Sélectionnez une catégorie.");
            return;
        }
        formulaire.effacerErreurs();
        try {
            BigDecimal t = tauxSaisi();
            Ligne choisieParente = (Ligne) parent.getSelectedItem();
            Long nouveauParent = choisieParente == null || choisieParente.categorie() == null ? null
                    : choisieParente.categorie().getId();
            Taches.lancer(this, () -> services().categories.modifier(moi(), l.categorie().getId(), nouveauParent,
                    nom.getText(), t),
                    c -> actualiser(), erreur -> formulaire.signaler(this, erreur));
        } catch (ValidationException e) {
            formulaire.signaler(this, e);
        }
    }

    private void supprimer() {
        Ligne l = modele.selection(table);
        if (l == null) {
            Messages.info(this, "Sélectionnez une catégorie.");
            return;
        }
        if (Messages.confirmer(this, "Supprimer la catégorie « " + l.categorie().getNom() + " » ?")) {
            Taches.lancer(this, () -> {
                services().categories.supprimer(moi(), l.categorie().getId());
                return null;
            }, r -> actualiser());
        }
    }
}
