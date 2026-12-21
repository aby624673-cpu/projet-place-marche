package com.placemarche.ui;

import com.placemarche.modele.Categorie;
import com.placemarche.modele.CritereRecherche;
import com.placemarche.modele.ProduitResume;
import com.placemarche.modele.Role;
import com.placemarche.modele.Tri;
import com.placemarche.modele.Utilisateur;
import com.placemarche.util.Formats;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * Page d'accueil : bandeau d'accroche avec recherche, catégories, nouveautés, atouts de la plateforme
 * et invitation à vendre. Elle s'adapte au visiteur, au client, au vendeur et à l'administrateur.
 */
public class VueAccueil extends Vue {

    /** Contenu qui suit la largeur de la fenêtre (pas de défilement horizontal). */
    private static final class Defilable extends JPanel implements Scrollable {
        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction) {
            return 24;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle r, int orientation, int direction) {
            return 200;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    private static final Color[] TEINTES = {new Color(0x0F, 0x4F, 0x4A), new Color(0xC2, 0x7C, 0x0E),
            new Color(0x2F, 0x6D, 0x9E), new Color(0x8A, 0x3B, 0x5C), new Color(0x4C, 0x7A, 0x34),
            new Color(0x9C, 0x4A, 0x2A)};

    private final JPanel contenu = new Defilable();
    private final JTextField recherche = new JTextField(34);

    public VueAccueil(FenetrePrincipale fenetre) {
        super(fenetre);
        setBorder(BorderFactory.createEmptyBorder());
        contenu.setLayout(new BoxLayout(contenu, BoxLayout.Y_AXIS));
        contenu.setBackground(Theme.FOND);
        JScrollPane defilement = new JScrollPane(contenu);
        defilement.setBorder(BorderFactory.createEmptyBorder());
        defilement.getVerticalScrollBar().setUnitIncrement(24);
        add(defilement, BorderLayout.CENTER);
    }

    @Override
    public void actualiser() {
        construire(List.of(), List.of());          // affichage immédiat, sans attendre la base
        Taches.lancer(this, () -> new Object[]{services().recherche.categories(),
                services().recherche.rechercher(new CritereRecherche().tri(Tri.NOUVEAUTE).taille(8)).produits()},
                r -> {
                    @SuppressWarnings("unchecked")
                    List<Categorie> categories = (List<Categorie>) r[0];
                    @SuppressWarnings("unchecked")
                    List<ProduitResume> nouveautes = (List<ProduitResume>) r[1];
                    construire(categories, nouveautes);
                }, erreur -> { });
    }

    private void construire(List<Categorie> categories, List<ProduitResume> nouveautes) {
        contenu.removeAll();
        contenu.add(bandeau());
        contenu.add(atouts());
        contenu.add(sectionCategories(categories));
        contenu.add(sectionNouveautes(nouveautes));
        contenu.add(invitationVendeur());
        contenu.add(pied());
        contenu.revalidate();
        contenu.repaint();
    }

    // ------------------------------------------------------------------ bandeau d'accroche

    private JComponent bandeau() {
        Utilisateur u = moi();
        Theme.PanneauDegrade b = new Theme.PanneauDegrade(Theme.VERT, Theme.TURQUOISE);
        b.setLayout(new BoxLayout(b, BoxLayout.Y_AXIS));
        b.setBorder(BorderFactory.createEmptyBorder(38, 44, 38, 44));
        b.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel sur = etiquette(u == null ? "PLACE DE MARCHÉ · ARTISANS ET COMMERÇANTS DU SÉNÉGAL"
                : "BONJOUR " + u.getNom().toUpperCase(), 12.5f, Font.BOLD, Theme.OR);
        JLabel titre = etiquette("<html>Tout le meilleur des vendeurs locaux,<br>dans une seule commande.</html>",
                34f, Font.BOLD, Color.WHITE);
        JLabel sous = etiquette("<html>Comparez les offres de plusieurs vendeurs, payez une seule fois, "
                + "suivez vos colis jusqu'à la livraison.</html>", 16f, Font.PLAIN, new Color(0xE3, 0xF1, 0xEE));
        b.add(sur);
        b.add(Box.createVerticalStrut(8));
        b.add(titre);
        b.add(Box.createVerticalStrut(10));
        b.add(sous);
        b.add(Box.createVerticalStrut(22));

        JPanel barre = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        barre.setOpaque(false);
        barre.setAlignmentX(Component.LEFT_ALIGNMENT);
        recherche.setFont(Theme.police(Font.PLAIN, 16f));
        recherche.setPreferredSize(new Dimension(440, 44));
        recherche.setToolTipText("Ex. : casserole, vase, perceuse…");
        recherche.addActionListener(e -> lancerRecherche());
        JButton chercher = Theme.bouton("Rechercher", this::lancerRecherche);
        chercher.setBackground(Theme.OR);
        chercher.setForeground(Theme.TEXTE);
        chercher.setFont(Theme.police(Font.BOLD, 15f));
        chercher.setPreferredSize(new Dimension(150, 44));
        barre.add(recherche);
        barre.add(chercher);
        b.add(barre);
        b.add(Box.createVerticalStrut(18));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);
        actions.add(lien("Parcourir tout le catalogue", () -> fenetre.afficher("catalogue")));
        if (u == null) {
            actions.add(lien("Se connecter / Créer un compte", () -> fenetre.demanderConnexion()));
        } else if (u.getRole() == Role.CLIENT) {
            actions.add(lien("Mon panier", () -> fenetre.afficher("panier")));
            actions.add(lien("Mes commandes", () -> fenetre.afficher("commandes")));
        } else if (u.getRole() == Role.VENDEUR) {
            actions.add(lien("Mon tableau de bord", () -> fenetre.afficher("tdb")));
            actions.add(lien("Mes offres", () -> fenetre.afficher("offres")));
        } else {
            actions.add(lien("Tableau de bord", () -> fenetre.afficher("tdb")));
        }
        b.add(actions);
        return b;
    }

    private void lancerRecherche() {
        fenetre.rechercherDansCatalogue(recherche.getText());
    }

    // ------------------------------------------------------------------ atouts

    private JComponent atouts() {
        JPanel ligne = new JPanel(new GridLayout(1, 4, 14, 0));
        ligne.setOpaque(false);
        ligne.setBorder(BorderFactory.createEmptyBorder(22, 44, 6, 44));
        ligne.setAlignmentX(Component.LEFT_ALIGNMENT);
        ligne.add(atout("Plusieurs vendeurs, une commande", "Un seul panier, un seul paiement, chaque vendeur prépare sa part."));
        ligne.add(atout("Paiement sécurisé", "Votre carte n'est jamais conservée. Annulation avec remboursement intégral."));
        ligne.add(atout("Suivi de colis", "Préparation, expédition, transit, livraison : chaque étape est datée."));
        ligne.add(atout("Avis vérifiés", "Seuls les clients livrés peuvent noter un produit."));
        return ligne;
    }

    private JPanel atout(String titre, String texte) {
        JPanel c = Theme.carteBlanche(14);
        c.setLayout(new BorderLayout(0, 6));
        JLabel t = etiquette(html(titre, 140), 15f, Font.BOLD, Theme.VERT);
        JLabel d = etiquette(html(texte, 140), 13f, Font.PLAIN, Theme.GRIS_TEXTE);
        c.add(t, BorderLayout.NORTH);
        c.add(d, BorderLayout.CENTER);
        return c;
    }

    // ------------------------------------------------------------------ catégories

    private JComponent sectionCategories(List<Categorie> categories) {
        JPanel s = section("Parcourir par catégorie");
        JPanel puces = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        puces.setOpaque(false);
        puces.setAlignmentX(Component.LEFT_ALIGNMENT);
        int i = 0;
        for (Categorie c : categories) {
            if (c.getParentId() != null) {
                continue;
            }
            Color teinte = TEINTES[i++ % TEINTES.length];
            JButton puce = new JButton(c.getNom());
            puce.setFont(Theme.police(Font.BOLD, 15f));
            puce.setForeground(Color.WHITE);
            puce.setBackground(teinte);
            puce.setOpaque(true);
            puce.setFocusPainted(false);
            puce.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            puce.setPreferredSize(new Dimension(Math.max(130, c.getNom().length() * 11 + 44), 46));
            long id = c.getId();
            puce.addActionListener(e -> fenetre.ouvrirCatalogueCategorie(id));
            puces.add(puce);
        }
        if (i == 0) {
            puces.add(etiquette("Les catégories apparaîtront ici.", 13f, Font.ITALIC, Theme.GRIS_TEXTE));
        }
        s.add(puces);
        return s;
    }

    // ------------------------------------------------------------------ nouveautés

    private JComponent sectionNouveautes(List<ProduitResume> produits) {
        JPanel s = section("Nouveautés");
        if (produits.isEmpty()) {
            s.add(etiquette("Aucun produit en vente pour le moment.", 13f, Font.ITALIC, Theme.GRIS_TEXTE));
            return s;
        }
        JPanel grille = new JPanel(new GridLayout(0, 4, 14, 14));
        grille.setOpaque(false);
        grille.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (ProduitResume p : produits) {
            grille.add(carteProduit(p));
        }
        for (int k = produits.size() % 4; k != 0 && k < 4; k++) {
            grille.add(Box.createGlue());                    // compléter la dernière ligne
        }
        s.add(grille);
        JPanel suite = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 12));
        suite.setOpaque(false);
        suite.setAlignmentX(Component.LEFT_ALIGNMENT);
        suite.add(Theme.boutonPrincipal("Voir tous les produits", () -> fenetre.afficher("catalogue")));
        s.add(suite);
        return s;
    }

    private JComponent carteProduit(ProduitResume p) {
        Color teinte = TEINTES[(int) (Math.abs(p.categorieId()) % TEINTES.length)];
        JPanel carte = new JPanel(new BorderLayout());
        carte.setBackground(Color.WHITE);
        carte.setBorder(BorderFactory.createLineBorder(Theme.BORDURE));
        carte.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JLabel visuel = new JLabel(p.nom().substring(0, 1).toUpperCase(), SwingConstants.CENTER);
        visuel.setOpaque(true);
        visuel.setBackground(teinte);
        visuel.setForeground(new Color(255, 255, 255, 210));
        visuel.setFont(Theme.police(Font.BOLD, 46f));
        visuel.setPreferredSize(new Dimension(10, 96));
        carte.add(visuel, BorderLayout.NORTH);

        JPanel infos = new JPanel();
        infos.setOpaque(false);
        infos.setLayout(new BoxLayout(infos, BoxLayout.Y_AXIS));
        infos.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        infos.add(etiquette(html(echapper(p.nom()), 150), 14f, Font.BOLD, Theme.TEXTE));
        if (p.marque() != null && !p.marque().isBlank()) {
            infos.add(etiquette(p.marque(), 12f, Font.PLAIN, Theme.GRIS_TEXTE));
        }
        infos.add(Box.createVerticalStrut(6));
        infos.add(etiquette("à partir de", 11f, Font.PLAIN, Theme.GRIS_TEXTE));
        infos.add(etiquette(Formats.montant(p.prixMin()), 16f, Font.BOLD, Theme.VERT));
        String note = p.noteMoyenne() <= 0 ? "Pas encore d'avis" : String.format("★ %.1f / 5", p.noteMoyenne());
        infos.add(etiquette(note + "  ·  " + p.nbOffres() + (p.nbOffres() > 1 ? " offres" : " offre"), 12f,
                Font.PLAIN, Theme.GRIS_TEXTE));
        carte.add(infos, BorderLayout.CENTER);

        MouseAdapter ouvrir = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                Taches.lancer(VueAccueil.this, () -> services().recherche.fiche(p.produitId()),
                        fiche -> new DialogueProduit(fenetre, fiche).setVisible(true));
            }
        };
        carte.addMouseListener(ouvrir);
        visuel.addMouseListener(ouvrir);
        infos.addMouseListener(ouvrir);
        return carte;
    }

    // ------------------------------------------------------------------ invitation à vendre

    private JComponent invitationVendeur() {
        Utilisateur u = moi();
        JPanel s = section(null);
        Theme.PanneauDegrade bande = new Theme.PanneauDegrade(new Color(0xC2, 0x7C, 0x0E), Theme.OR);
        bande.setLayout(new BorderLayout(20, 0));
        bande.setBorder(BorderFactory.createEmptyBorder(22, 28, 22, 28));
        bande.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel texte = new JPanel(new GridLayout(2, 1, 0, 4));
        texte.setOpaque(false);
        texte.add(etiquette("Vous êtes artisan ou commerçant ?", 20f, Font.BOLD, Color.WHITE));
        texte.add(etiquette("<html>Ouvrez votre boutique, publiez vos produits et laissez la plateforme encaisser pour vous.</html>",
                14f, Font.PLAIN, Color.WHITE));
        bande.add(texte, BorderLayout.CENTER);
        String libelle;
        Runnable action;
        if (u == null) {
            libelle = "Créer mon compte vendeur";
            action = () -> fenetre.demanderConnexion();
        } else if (u.getRole() == Role.VENDEUR) {
            libelle = "Gérer mes offres";
            action = () -> fenetre.afficher("offres");
        } else if (u.getRole() == Role.CLIENT) {
            libelle = "Ouvrir ma boutique";
            action = () -> fenetre.afficher("boutique");
        } else {
            libelle = "Modérer les boutiques";
            action = () -> fenetre.afficher("boutiques");
        }
        JButton b = Theme.boutonPrincipal(libelle, action);
        b.setFont(Theme.police(Font.BOLD, 15f));
        b.setPreferredSize(new Dimension(230, 46));
        JPanel droite = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 12));
        droite.setOpaque(false);
        droite.add(b);
        bande.add(droite, BorderLayout.EAST);
        s.add(bande);
        return s;
    }

    private JComponent pied() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.CENTER));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setBorder(BorderFactory.createEmptyBorder(8, 0, 18, 0));
        p.add(etiquette("Place de marché multi-vendeurs · ISEP Amadou Trawaré · Diamniadio", 12f, Font.PLAIN, Theme.GRIS_TEXTE));
        return p;
    }

    // ------------------------------------------------------------------ outils

    private JPanel section(String titre) {
        JPanel s = new JPanel();
        s.setOpaque(false);
        s.setLayout(new BoxLayout(s, BoxLayout.Y_AXIS));
        s.setBorder(BorderFactory.createEmptyBorder(20, 44, 6, 44));
        s.setAlignmentX(Component.LEFT_ALIGNMENT);
        if (titre != null) {
            JLabel t = etiquette(titre, 22f, Font.BOLD, Theme.VERT);
            t.setAlignmentX(Component.LEFT_ALIGNMENT);
            t.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
            s.add(t);
        }
        return s;
    }

    private static JLabel etiquette(String texte, float taille, int style, Color couleur) {
        JLabel l = new JLabel(texte);
        l.setFont(Theme.police(style, taille));
        l.setForeground(couleur);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private JButton lien(String texte, Runnable action) {
        JButton b = new JButton(texte);
        b.setFont(Theme.police(Font.BOLD, 14f));
        b.setForeground(Color.WHITE);
        b.setContentAreaFilled(false);
        b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(255, 255, 255, 170), 1, true),
                BorderFactory.createEmptyBorder(7, 16, 7, 16)));
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> action.run());
        return b;
    }

    /** Texte qui passe à la ligne à une largeur fixe (une étiquette Swing ne le fait pas toute seule). */
    private static String html(String texte, int largeur) {
        return "<html><body style='width:" + largeur + "px'>" + texte + "</body></html>";
    }

    private static String echapper(String t) {
        return t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
