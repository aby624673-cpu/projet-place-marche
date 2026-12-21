package com.placemarche.ui;

import com.placemarche.modele.Categorie;
import com.placemarche.modele.CritereRecherche;
import com.placemarche.modele.ProduitResume;
import com.placemarche.modele.ResultatRecherche;
import com.placemarche.modele.Tri;
import com.placemarche.util.Formats;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** EF-30 : recherche à facettes (filtres sur le côté avec effectifs, résultats paginés dans un tableau). */
public class VueCatalogue extends Vue {

    private record ItemCategorie(Long id, String libelle) {
        @Override
        public String toString() {
            return libelle;
        }
    }

    private static final int TAILLE_PAGE = 20;

    private final JTextField recherche = new JTextField(18);
    private final JComboBox<ItemCategorie> categorie = new JComboBox<>();
    private final JComboBox<Tri> tri = new JComboBox<>(Tri.values());
    private final JTextField prixMin = new JTextField(7);
    private final JTextField prixMax = new JTextField(7);
    private final JCheckBox disponibles = new JCheckBox("En stock");
    private final JComboBox<String> note = new JComboBox<>(new String[]{"Toutes notes", "★ 1 et +", "★ 2 et +",
            "★ 3 et +", "★ 4 et +"});
    private final JLabel message = Theme.erreur();
    private final JLabel total = new JLabel(" ");
    private final JLabel pageLabel = new JLabel("Page 1 / 1");
    private final JPanel panneauFacettes = new JPanel();
    private final Map<String, Set<String>> selections = new LinkedHashMap<>();
    private final ModeleTableau<ProduitResume> modele = new ModeleTableau<>(
            ModeleTableau.<ProduitResume>texte("Produit", ProduitResume::nom),
            ModeleTableau.<ProduitResume>texte("Marque", p -> p.marque() == null ? "" : p.marque()),
            ModeleTableau.<ProduitResume>montant("À partir de", ProduitResume::prixMin),
            ModeleTableau.<ProduitResume>entier("Offres", ProduitResume::nbOffres),
            ModeleTableau.<ProduitResume>texte("Note", p -> p.noteMoyenne() <= 0 ? "—"
                    : String.format("%.1f / 5", p.noteMoyenne())));
    private final JTable table = ModeleTableau.table(modele);
    private int page = 1;
    private int nbPages = 1;
    private boolean chargement;
    private Long categorieEnAttente;       // catégorie demandée depuis l'accueil, appliquée au prochain chargement

    public VueCatalogue(FenetrePrincipale fenetre) {
        super(fenetre);
        add(Theme.titre("Catalogue"), BorderLayout.NORTH);

        JPanel haut = new JPanel(new BorderLayout());
        haut.setOpaque(false);
        JPanel filtres = Theme.barre(new JLabel("Recherche"), recherche, new JLabel("Catégorie"), categorie,
                new JLabel("Tri"), tri);
        JPanel filtres2 = Theme.barre(new JLabel("Prix de"), prixMin, new JLabel("à"), prixMax, disponibles, note,
                Theme.boutonPrincipal("Rechercher", () -> lancer(1)), Theme.bouton("Réinitialiser", this::reinitialiser));
        JPanel blocFiltres = new JPanel();
        blocFiltres.setOpaque(false);
        blocFiltres.setLayout(new BoxLayout(blocFiltres, BoxLayout.Y_AXIS));
        blocFiltres.add(filtres);
        blocFiltres.add(filtres2);
        haut.add(blocFiltres, BorderLayout.CENTER);
        haut.add(message, BorderLayout.SOUTH);

        panneauFacettes.setLayout(new BoxLayout(panneauFacettes, BoxLayout.Y_AXIS));
        panneauFacettes.setBackground(java.awt.Color.WHITE);
        panneauFacettes.setBorder(Theme.marge(8));
        JScrollPane facettes = new JScrollPane(panneauFacettes);
        facettes.setPreferredSize(new Dimension(240, 0));
        facettes.setBorder(BorderFactory.createTitledBorder("Filtres"));

        JPanel pagination = Theme.barre(Theme.bouton("◀", () -> lancer(page - 1)), pageLabel,
                Theme.bouton("▶", () -> lancer(page + 1)), total,
                Theme.boutonPrincipal("Voir la fiche", this::ouvrirSelection));
        JPanel centre = new JPanel(new BorderLayout());
        centre.setOpaque(false);
        centre.add(new JScrollPane(table), BorderLayout.CENTER);
        centre.add(pagination, BorderLayout.SOUTH);

        JPanel corps = new JPanel(new BorderLayout(10, 0));
        corps.setOpaque(false);
        corps.add(haut, BorderLayout.NORTH);
        corps.add(facettes, BorderLayout.WEST);
        corps.add(centre, BorderLayout.CENTER);
        add(corps, BorderLayout.CENTER);

        recherche.addActionListener(e -> lancer(1));
        tri.addActionListener(e -> {
            if (!chargement) {
                lancer(1);
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    ouvrirSelection();
                }
            }
        });
    }

    /** Prépare une recherche venant de l'accueil ou de la barre de recherche rapide, avant l'affichage de l'écran. */
    public void preparer(String texte, Long categorieId) {
        recherche.setText(texte == null ? "" : texte);
        categorieEnAttente = categorieId;
        selections.clear();
        prixMin.setText("");
        prixMax.setText("");
        disponibles.setSelected(false);
        note.setSelectedIndex(0);
    }

    @Override
    public void actualiser() {
        Taches.lancer(this, () -> services().recherche.categories(), categories -> {
            chargement = true;
            ItemCategorie choisie = (ItemCategorie) categorie.getSelectedItem();
            categorie.removeAllItems();
            categorie.addItem(new ItemCategorie(null, "Toutes les catégories"));
            ajouterCategories(categories, null, 0);
            Long souhaitee = categorieEnAttente != null ? categorieEnAttente : (choisie == null ? null : choisie.id());
            categorieEnAttente = null;
            if (souhaitee != null) {
                for (int i = 0; i < categorie.getItemCount(); i++) {
                    if (java.util.Objects.equals(categorie.getItemAt(i).id(), souhaitee)) {
                        categorie.setSelectedIndex(i);
                    }
                }
            }
            chargement = false;
            lancer(1);
        });
    }

    private void ajouterCategories(List<Categorie> toutes, Long parent, int niveau) {
        for (Categorie c : toutes) {
            if (java.util.Objects.equals(c.getParentId(), parent)) {
                categorie.addItem(new ItemCategorie(c.getId(), "   ".repeat(niveau) + c.getNom()));
                ajouterCategories(toutes, c.getId(), niveau + 1);
            }
        }
    }

    private void reinitialiser() {
        recherche.setText("");
        prixMin.setText("");
        prixMax.setText("");
        disponibles.setSelected(false);
        note.setSelectedIndex(0);
        categorie.setSelectedIndex(0);
        selections.clear();
        lancer(1);
    }

    private CritereRecherche critere(int numeroPage) {
        CritereRecherche c = new CritereRecherche().texte(recherche.getText()).page(numeroPage).taille(TAILLE_PAGE)
                .tri((Tri) tri.getSelectedItem()).disponibleSeulement(disponibles.isSelected());
        ItemCategorie item = (ItemCategorie) categorie.getSelectedItem();
        if (item != null) {
            c.categorie(item.id());
        }
        if (note.getSelectedIndex() > 0) {
            c.noteMin(note.getSelectedIndex());
        }
        if (!prixMin.getText().isBlank()) {
            c.prixMin(Formats.lireMontant(prixMin.getText()));
        }
        if (!prixMax.getText().isBlank()) {
            c.prixMax(Formats.lireMontant(prixMax.getText()));
        }
        for (Map.Entry<String, Set<String>> e : selections.entrySet()) {
            for (String valeur : e.getValue()) {
                switch (e.getKey()) {
                    case "Marque" -> c.marque(valeur);
                    case "Vendeur" -> c.boutiqueNom(valeur);
                    default -> c.attribut(e.getKey(), valeur);
                }
            }
        }
        return c;
    }

    private void lancer(int numeroPage) {
        if (chargement || numeroPage < 1 || (numeroPage > nbPages && numeroPage > page)) {
            return;
        }
        message.setText(" ");
        CritereRecherche c;
        try {
            c = critere(numeroPage);
        } catch (NumberFormatException e) {
            message.setText("Les prix doivent être des nombres (ex. 12500).");
            return;
        }
        Taches.lancer(this, () -> services().recherche.rechercher(c), resultat -> afficher(resultat, numeroPage),
                erreur -> {
                    com.placemarche.modele.ValidationException v = Messages.champ(erreur);
                    if (v != null) {
                        message.setText(v.getMessage());
                    } else {
                        Messages.erreur(this, erreur);
                    }
                });
    }

    private void afficher(ResultatRecherche r, int numeroPage) {
        page = numeroPage;
        nbPages = r.nombrePages();
        modele.setDonnees(r.produits());
        pageLabel.setText("Page " + page + " / " + nbPages);
        total.setText(r.total() + " produit(s)");
        panneauFacettes.removeAll();
        for (Map.Entry<String, Map<String, Long>> facette : r.facettes().entrySet()) {
            if (facette.getValue().isEmpty()) {
                continue;
            }
            String nom = facette.getKey();
            JLabel titre = new JLabel(Character.toUpperCase(nom.charAt(0)) + nom.substring(1));
            titre.setFont(Theme.POLICE_GRAS);
            titre.setForeground(Theme.VERT);
            titre.setBorder(BorderFactory.createEmptyBorder(8, 0, 2, 0));
            panneauFacettes.add(titre);
            for (Map.Entry<String, Long> valeur : facette.getValue().entrySet()) {
                JCheckBox caseValeur = new JCheckBox(valeur.getKey() + " (" + valeur.getValue() + ")");
                caseValeur.setOpaque(false);
                caseValeur.setSelected(selections.getOrDefault(nom, Set.of()).contains(valeur.getKey()));
                caseValeur.addActionListener(e -> {
                    Set<String> choisies = selections.computeIfAbsent(nom, k -> new LinkedHashSet<>());
                    if (caseValeur.isSelected()) {
                        choisies.add(valeur.getKey());
                    } else {
                        choisies.remove(valeur.getKey());
                    }
                    lancer(1);
                });
                panneauFacettes.add(caseValeur);
            }
        }
        panneauFacettes.add(Box.createVerticalGlue());
        panneauFacettes.revalidate();
        panneauFacettes.repaint();
    }

    private void ouvrirSelection() {
        ProduitResume p = modele.selection(table);
        if (p == null) {
            Messages.info(this, "Sélectionnez d'abord un produit dans la liste.");
            return;
        }
        Taches.lancer(this, () -> services().recherche.fiche(p.produitId()),
                fiche -> new DialogueProduit(fenetre, fiche).setVisible(true));
    }
}
