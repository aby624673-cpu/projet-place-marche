package com.placemarche.ui;

import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;
import com.placemarche.service.Session;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Font;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/** Fenêtre unique : le même menu latéral sur tous les écrans, adapté au rôle (EF-29). */
public class FenetrePrincipale extends JFrame {

    private record Entree(String libelle, Function<FenetrePrincipale, Vue> fabrique) {
    }

    private final CardLayout cartes = new CardLayout();
    private final JPanel contenu = new JPanel(cartes);
    private final JPanel menu = new JPanel();
    private final Map<String, Vue> vues = new LinkedHashMap<>();
    private final Map<String, JButton> boutons = new LinkedHashMap<>();
    private final JPanel entete = new JPanel(new BorderLayout());
    private final JLabel libelleUtilisateur = new JLabel();
    private final JTextField rechercheRapide = new JTextField(22);

    public FenetrePrincipale() {
        super("Place de marché multi-vendeurs");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1180, 760);
        setMinimumSize(new Dimension(980, 620));
        setLocationRelativeTo(null);
        setExtendedState(MAXIMIZED_BOTH);      // la fenêtre ne dépasse jamais l écran (barre des tâches)

        menu.setLayout(new BoxLayout(menu, BoxLayout.Y_AXIS));
        menu.setBackground(Theme.VERT);
        menu.setBorder(BorderFactory.createEmptyBorder(12, 8, 12, 8));
        entete.setBackground(Color.WHITE);
        entete.setBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, Theme.OR));

        add(entete, BorderLayout.NORTH);
        add(menu, BorderLayout.WEST);
        add(contenu, BorderLayout.CENTER);
        construire();
        avertirProduitsExpires();
    }

    // Reconstruit le menu et les écrans selon l'utilisateur connecté
    private void construire() {
        Utilisateur u = Session.utilisateur();
        vues.clear();
        boutons.clear();
        contenu.removeAll();
        menu.removeAll();
        entete.removeAll();

        JButton marque = new JButton("Place de marché");
        marque.setFont(Theme.police(Font.BOLD, 20f));
        marque.setForeground(Theme.VERT);
        marque.setContentAreaFilled(false);
        marque.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        marque.setFocusPainted(false);
        marque.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        marque.addActionListener(e -> afficher("accueil"));
        entete.add(marque, BorderLayout.WEST);

        // recherche rapide, disponible sur tous les écrans
        rechercheRapide.setFont(Theme.POLICE);
        rechercheRapide.setToolTipText("Rechercher un produit…");
        rechercheRapide.addActionListener(e -> rechercherDansCatalogue(rechercheRapide.getText()));
        JButton loupe = Theme.boutonPrincipal("Rechercher", () -> rechercherDansCatalogue(rechercheRapide.getText()));
        JPanel milieu = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 8));
        milieu.setOpaque(false);
        milieu.add(rechercheRapide);
        milieu.add(loupe);
        entete.add(milieu, BorderLayout.CENTER);

        JPanel droite = Theme.barre();
        if (u == null) {
            libelleUtilisateur.setText("Visiteur");
            droite.add(libelleUtilisateur);
            droite.add(Theme.boutonPrincipal("Se connecter", this::retourConnexion));
        } else {
            libelleUtilisateur.setText(u.getNom() + "  (" + libelleRole(u.getRole()) + ")");
            droite.add(libelleUtilisateur);
            droite.add(Theme.bouton("Déconnexion", this::deconnecter));
        }
        entete.add(droite, BorderLayout.EAST);

        Map<String, Entree> entrees = new LinkedHashMap<>();
        entrees.put("accueil", new Entree("Accueil", VueAccueil::new));
        if (u != null && u.getRole() == Role.VENDEUR) {
            entrees.put("tdb", new Entree("Tableau de bord", TableauBordVendeurVue::new));
            entrees.put("offres", new Entree("Mes offres", VueOffres::new));
            entrees.put("souscmd", new Entree("Sous-commandes", VueSousCommandes::new));
            entrees.put("releve", new Entree("Relevé", VueReleve::new));
        }
        if (u != null && u.getRole() == Role.ADMIN) {
            entrees.put("tdb", new Entree("Tableau de bord", TableauBordAdminVue::new));
            entrees.put("boutiques", new Entree("Modération boutiques", VueModerationBoutiques::new));
            entrees.put("categories", new Entree("Catégories", VueCategories::new));
            entrees.put("commissions", new Entree("Commissions", VueCommissions::new));
        }
        entrees.put("catalogue", new Entree("Catalogue", VueCatalogue::new));
        if (u != null && u.getRole() != Role.ADMIN) {
            entrees.put("panier", new Entree("Mon panier", VuePanier::new));
            entrees.put("commandes", new Entree("Mes commandes", VueCommandes::new));
            entrees.put("adresses", new Entree("Mes adresses", VueAdresses::new));
            entrees.put("boutique", new Entree(u.getRole() == Role.VENDEUR ? "Mes boutiques" : "Ouvrir une boutique",
                    VueMesBoutiques::new));
        }
        if (u != null) {
            entrees.put("compte", new Entree("Mon compte", VueMonCompte::new));
        }
        for (Map.Entry<String, Entree> e : entrees.entrySet()) {
            JButton b = new JButton(e.getValue().libelle());
            b.setAlignmentX(LEFT_ALIGNMENT);
            b.setMaximumSize(new Dimension(190, 36));
            b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setFont(Theme.POLICE_GRAS);
            b.setFocusPainted(false);
            b.setBackground(Theme.VERT);
            b.setForeground(Color.WHITE);
            b.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
            b.addActionListener(ev -> afficher(e.getKey()));
            menu.add(b);
            menu.add(Box.createVerticalStrut(4));
            boutons.put(e.getKey(), b);
            Vue vue = e.getValue().fabrique().apply(this);
            vues.put(e.getKey(), vue);
            contenu.add(vue, e.getKey());
        }
        menu.add(Box.createVerticalGlue());
        menu.setPreferredSize(new Dimension(204, 0));
        // le vendeur et l'administrateur arrivent sur leur tableau de bord, les autres sur l'accueil
        afficher(u != null && (u.getRole() == Role.VENDEUR || u.getRole() == Role.ADMIN) ? "tdb" : "accueil");
        revalidate();
        repaint();
    }

    public void afficher(String cle) {
        Vue vue = vues.get(cle);
        if (vue == null) {
            return;
        }
        for (Map.Entry<String, JButton> e : boutons.entrySet()) {
            boolean actif = e.getKey().equals(cle);
            e.getValue().setBackground(actif ? Theme.OR : Theme.VERT);
            e.getValue().setForeground(actif ? Theme.TEXTE : Color.WHITE);
            e.getValue().setOpaque(true);
        }
        cartes.show(contenu, cle);
        vue.actualiser();
    }

    /** Ouvre le catalogue avec une recherche (accueil ou barre de recherche rapide). */
    public void rechercherDansCatalogue(String texte) {
        Vue v = vues.get("catalogue");
        if (v instanceof VueCatalogue catalogue) {
            catalogue.preparer(texte, null);
            afficher("catalogue");
        }
    }

    /** Ouvre le catalogue filtré sur une catégorie (puces de l'accueil). */
    public void ouvrirCatalogueCategorie(long categorieId) {
        Vue v = vues.get("catalogue");
        if (v instanceof VueCatalogue catalogue) {
            catalogue.preparer("", categorieId);
            afficher("catalogue");
        }
    }

    /** Met à jour le nom affiché en haut à droite après une modification du compte. */
    public void actualiserUtilisateur(Utilisateur u) {
        libelleUtilisateur.setText(u.getNom() + "  (" + libelleRole(u.getRole()) + ")");
    }

    /** Appelé quand le rôle a pu changer (boutique validée) : relit l'utilisateur et reconstruit le menu. */
    public void rafraichirRole() {
        Utilisateur u = Session.utilisateur();
        if (u == null) {
            return;
        }
        Taches.lancer(this, () -> Application.services().utilisateurs.recharger(u.getId()), frais -> {
            if (frais.getRole() != u.getRole()) {
                Session.ouvrir(frais);
                construire();
                avertirProduitsExpires();
                Messages.info(this, "Votre espace a été mis à jour : vous êtes maintenant " + libelleRole(frais.getRole())
                        + ".");
            }
        }, erreur -> { });
    }

    /** Au démarrage de la session d'un vendeur : message si des produits ont atteint leur date d'expiration. */
    private void avertirProduitsExpires() {
        Utilisateur u = Session.utilisateur();
        if (u == null || u.getRole() != Role.VENDEUR) {
            return;
        }
        Taches.lancer(this, () -> Application.services().consultation.alertesExpiration(u), alerte -> {
            if (alerte.estVide()) {
                return;
            }
            StringBuilder sb = new StringBuilder();
            if (!alerte.expirees().isEmpty()) {
                sb.append("⚠ ").append(alerte.expirees().size()).append(" produit(s) ont atteint leur date d'expiration ")
                        .append("(ils ne sont plus visibles par les clients) :\n");
                for (var op : alerte.expirees()) {
                    sb.append("   • ").append(op.produitNom()).append(" — expiré le ")
                            .append(com.placemarche.util.Formats.date(op.offre().getDateExpiration())).append('\n');
                }
            }
            if (!alerte.bientotExpirees().isEmpty()) {
                if (sb.length() > 0) {
                    sb.append('\n');
                }
                sb.append(alerte.bientotExpirees().size()).append(" produit(s) expirent dans les 7 prochains jours :\n");
                for (var op : alerte.bientotExpirees()) {
                    sb.append("   • ").append(op.produitNom()).append(" — le ")
                            .append(com.placemarche.util.Formats.date(op.offre().getDateExpiration())).append('\n');
                }
            }
            sb.append("\nOuvrez le Tableau de bord pour les retirer de la vente, ou « Mes offres » pour changer la date (nouveau lot).");
            javax.swing.JOptionPane.showMessageDialog(this, sb.toString(), "Produits expirés ou bientôt expirés",
                    javax.swing.JOptionPane.WARNING_MESSAGE);
        }, erreur -> { });
    }

    public void demanderConnexion() {
        Messages.info(this, "Connectez-vous ou créez un compte pour effectuer cette action.");
        retourConnexion();
    }

    private void deconnecter() {
        Session.fermer();
        retourConnexion();
    }

    private void retourConnexion() {
        new FenetreConnexion().setVisible(true);
        dispose();
    }

    private static String libelleRole(Role role) {
        return switch (role) {
            case CLIENT -> "client";
            case VENDEUR -> "vendeur";
            case ADMIN -> "administrateur";
        };
    }
}
