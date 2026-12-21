package com.placemarche.ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.table.JTableHeader;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FlowLayout;

/** Charte graphique unique : couleurs, polices, boutons et tableaux homogènes. */
public final class Theme {

    public static final Color VERT = new Color(0x0F, 0x4F, 0x4A);
    public static final Color VERT_CLAIR = new Color(0xE3, 0xF1, 0xEE);
    public static final Color OR = new Color(0xE8, 0xA3, 0x17);
    public static final Color FOND = new Color(0xF6, 0xF7, 0xF5);
    public static final Color TEXTE = new Color(0x22, 0x2B, 0x2A);
    public static final Color ERREUR = new Color(0xB4, 0x23, 0x18);
    public static final Color BORDURE = new Color(0xD5, 0xDB, 0xD8);

    public static final Color TURQUOISE = new Color(0x1B, 0x8A, 0x7E);
    public static final Color GRIS_TEXTE = new Color(0x5B, 0x66, 0x64);

    private static final String FAMILLE = choisirFamille();
    public static final Font POLICE = new Font(FAMILLE, Font.PLAIN, 14);
    public static final Font POLICE_GRAS = POLICE.deriveFont(Font.BOLD);
    public static final Font TITRE = new Font(FAMILLE, Font.BOLD, 24);
    public static final Font SOUS_TITRE = new Font(FAMILLE, Font.BOLD, 17);

    private Theme() {
    }

    private static String choisirFamille() {
        java.util.Set<String> disponibles = new java.util.HashSet<>(java.util.Arrays.asList(
                java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String f : new String[]{"Segoe UI", "Helvetica Neue", "Noto Sans", "DejaVu Sans"}) {
            if (disponibles.contains(f)) {
                return f;
            }
        }
        return "SansSerif";
    }

    public static Font police(int style, float taille) {
        return POLICE.deriveFont(style, taille);
    }

    /** Panneau à fond dégradé (bandeaux d'accueil et de connexion). */
    public static class PanneauDegrade extends JPanel {
        private final Color debut;
        private final Color fin;

        public PanneauDegrade(Color debut, Color fin) {
            this.debut = debut;
            this.fin = fin;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            g2.setPaint(new java.awt.GradientPaint(0, 0, debut, getWidth(), getHeight(), fin));
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Fond blanc avec fine bordure : cartes de contenu. */
    public static JPanel carteBlanche(int marge) {
        JPanel p = new JPanel();
        p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDURE),
                BorderFactory.createEmptyBorder(marge, marge, marge, marge)));
        return p;
    }

    public static void appliquer() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Exception ignore) {
            // le look and feel par défaut convient
        }
        UIManager.put("OptionPane.yesButtonText", "Oui");
        UIManager.put("OptionPane.noButtonText", "Non");
        UIManager.put("OptionPane.cancelButtonText", "Annuler");
        UIManager.put("OptionPane.okButtonText", "OK");
        UIManager.put("defaultFont", POLICE);
        UIManager.put("control", FOND);
        UIManager.put("nimbusBase", VERT);
        UIManager.put("nimbusFocus", OR);
        UIManager.put("nimbusSelectionBackground", VERT);
    }

    public static JButton bouton(String texte, Runnable action) {
        JButton bouton = new JButton(texte);
        bouton.setFont(POLICE_GRAS);
        bouton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        bouton.setFocusPainted(false);
        bouton.setMargin(new java.awt.Insets(6, 14, 6, 14));
        bouton.addActionListener(e -> action.run());
        return bouton;
    }

    public static JButton boutonPrincipal(String texte, Runnable action) {
        JButton bouton = bouton(texte, action);
        bouton.setBackground(VERT);
        bouton.setForeground(Color.WHITE);
        return bouton;
    }

    public static JLabel titre(String texte) {
        JLabel label = new JLabel(texte);
        label.setFont(TITRE);
        label.setForeground(VERT);
        return label;
    }

    public static JLabel sousTitre(String texte) {
        JLabel label = new JLabel(texte);
        label.setFont(SOUS_TITRE);
        label.setForeground(VERT);
        return label;
    }

    public static JLabel erreur() {
        JLabel label = new JLabel(" ");
        label.setForeground(ERREUR);
        label.setFont(POLICE.deriveFont(11.5f));
        return label;
    }

    public static Border marge(int m) {
        return BorderFactory.createEmptyBorder(m, m, m, m);
    }

    public static JPanel barre(JComponent... composants) {
        JPanel panneau = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        panneau.setOpaque(false);
        for (JComponent c : composants) {
            panneau.add(c);
        }
        return panneau;
    }

    /** Carte de chiffre clé pour les tableaux de bord. */
    public static JPanel carte(String libelle, JLabel valeur) {
        JPanel panneau = new JPanel(new BorderLayout(0, 4));
        panneau.setBackground(Color.WHITE);
        panneau.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDURE),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));
        JLabel titre = new JLabel(libelle, SwingConstants.LEFT);
        titre.setForeground(Color.GRAY);
        valeur.setFont(police(Font.BOLD, 26));
        valeur.setForeground(VERT);
        panneau.add(titre, BorderLayout.NORTH);
        panneau.add(valeur, BorderLayout.CENTER);
        return panneau;
    }

    public static void styler(JTable table) {
        table.setRowHeight(30);
        table.setFont(POLICE);
        table.setGridColor(BORDURE);
        table.setShowVerticalLines(false);
        table.setAutoCreateRowSorter(true);                 // tableaux triables
        table.setSelectionBackground(VERT_CLAIR);
        table.setSelectionForeground(TEXTE);
        JTableHeader entete = table.getTableHeader();
        entete.setFont(POLICE_GRAS);
        entete.setReorderingAllowed(false);
    }
}
