package com.placemarche.ui;

import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;
import com.placemarche.service.Session;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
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

    public FenetrePrincipale() {
        super("Place de marché multi-vendeurs");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1180, 760);
        setMinimumSize(new Dimension(980, 620));
        setLocationRelativeTo(null);

        menu.setLayout(new BoxLayout(menu, BoxLayout.Y_AXIS));
        menu.setBackground(Theme.VERT);
        menu.setBorder(BorderFactory.createEmptyBorder(12, 8, 12, 8));
        entete.setBackground(Color.WHITE);
        entete.setBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, Theme.OR));

        add(entete, BorderLayout.NORTH);
        add(menu, BorderLayout.WEST);
        add(contenu, BorderLayout.CENTER);
        construire();
    }

    // Reconstruit le menu et les écrans selon l'utilisateur connecté
    private void construire() {
        Utilisateur u = Session.utilisateur();
        vues.clear();
        boutons.clear();
        contenu.removeAll();
        menu.removeAll();
        entete.removeAll();

        JLabel marque = new JLabel("  Place de marché");
        marque.setFont(Theme.SOUS_TITRE);
        marque.setForeground(Theme.VERT);
        entete.add(marque, BorderLayout.WEST);
        JPanel droite = Theme.barre();
        if (u == null) {
            droite.add(new JLabel("Visiteur"));
            droite.add(Theme.boutonPrincipal("Se connecter", this::retourConnexion));
        } else {
            droite.add(new JLabel(u.getNom() + "  (" + libelleRole(u.getRole()) + ")"));
            droite.add(Theme.bouton("Déconnexion", this::deconnecter));
        }
        entete.add(droite, BorderLayout.EAST);

        Map<String, Entree> entrees = new LinkedHashMap<>();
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
        afficher(entrees.keySet().iterator().next());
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
                Messages.info(this, "Votre espace a été mis à jour : vous êtes maintenant " + libelleRole(frais.getRole())
                        + ".");
            }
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
