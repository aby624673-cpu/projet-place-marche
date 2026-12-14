package com.placemarche.ui.impression;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.print.PageFormat;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.util.ArrayList;
import java.util.List;

/** Mise en page d'un DocumentCommercial sur des pages (java.awt.print.Printable), avec pagination du tableau. */
public class ImpressionDocument implements Printable {

    private static final Color VERT = new Color(0x0F, 0x4F, 0x4A);
    private static final int HAUTEUR_LIGNE = 18;
    private static final int HAUTEUR_ENTETE_PAGE = 62;
    private static final int HAUTEUR_PIED = 26;

    private record Page(int debut, int fin, boolean premiere, boolean totaux) {
    }

    private final DocumentCommercial doc;
    private List<Page> pages;
    private double largeurPlan = -1;
    private double hauteurPlan = -1;

    public ImpressionDocument(DocumentCommercial doc) {
        this.doc = doc;
    }

    public int nombrePages(PageFormat pf) {
        planifier(pf);
        return pages.size();
    }

    @Override
    public int print(Graphics graphics, PageFormat pf, int indexPage) throws PrinterException {
        planifier(pf);
        if (indexPage >= pages.size()) {
            return NO_SUCH_PAGE;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(pf.getImageableX(), pf.getImageableY());
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            dessiner(g, pf, pages.get(indexPage), indexPage + 1, pages.size());
        } finally {
            g.dispose();
        }
        return PAGE_EXISTS;
    }

    // ------------------------------------------------------------------ pagination

    private int hauteurBlocs(double largeur) {
        int colonnes = Math.max(1, Math.min(2, doc.blocs.size()));
        int lignesParColonne = 0;
        int index = 0;
        int[] hauteurs = new int[colonnes];
        for (DocumentCommercial.Bloc b : doc.blocs) {
            hauteurs[index % colonnes] += 20 + b.lignes().size() * 15 + 8;
            index++;
        }
        for (int h : hauteurs) {
            lignesParColonne = Math.max(lignesParColonne, h);
        }
        return lignesParColonne;
    }

    private int hauteurTotaux() {
        return doc.totaux.isEmpty() && doc.notes.isEmpty() ? 0 : 14 + doc.totaux.size() * 18 + doc.notes.size() * 14 + 10;
    }

    private void planifier(PageFormat pf) {
        double l = pf.getImageableWidth();
        double h = pf.getImageableHeight();
        if (pages != null && l == largeurPlan && h == hauteurPlan) {
            return;
        }
        largeurPlan = l;
        hauteurPlan = h;
        pages = new ArrayList<>();
        int total = doc.lignes.size();
        int debut = 0;
        boolean premiere = true;
        while (true) {
            double dispo = h - HAUTEUR_PIED - HAUTEUR_LIGNE;              // - en-tête de tableau
            dispo -= premiere ? HAUTEUR_ENTETE_PAGE + 36 + hauteurBlocs(l) + 12 : 28;
            int capacite = Math.max(1, (int) (dispo / HAUTEUR_LIGNE));
            int fin = Math.min(total, debut + capacite);
            boolean derniere = fin >= total;
            if (derniere && hauteurTotaux() > 0) {
                double reste = dispo - (fin - debut) * HAUTEUR_LIGNE;
                if (reste < hauteurTotaux()) {
                    pages.add(new Page(debut, fin, premiere, false));        // les totaux passent à la page suivante
                    pages.add(new Page(fin, fin, false, true));
                    return;
                }
                pages.add(new Page(debut, fin, premiere, true));
                return;
            }
            pages.add(new Page(debut, fin, premiere, false));
            if (derniere) {
                return;
            }
            debut = fin;
            premiere = false;
        }
    }

    // ------------------------------------------------------------------ dessin

    private void dessiner(Graphics2D g, PageFormat pf, Page page, int numero, int nbPages) {
        double largeur = pf.getImageableWidth();
        double hauteur = pf.getImageableHeight();
        int y = 0;
        y = enTetePlateforme(g, largeur, y);
        if (page.premiere()) {
            y = titreDocument(g, largeur, y);
            y = blocs(g, largeur, y);
        } else {
            g.setFont(new Font("SansSerif", Font.BOLD, 11));
            g.setColor(Color.DARK_GRAY);
            g.drawString(doc.type + " n° " + doc.numero + " (suite)", 0, y + 14);
            y += 28;
        }
        if (!doc.colonnes.isEmpty() && (page.fin() > page.debut() || page.premiere())) {
            y = tableau(g, largeur, y, page);
        }
        if (page.totaux()) {
            totaux(g, largeur, y + 6);
        }
        g.setFont(new Font("SansSerif", Font.PLAIN, 9));
        g.setColor(Color.GRAY);
        String pied = "Place de marché ISEP — " + doc.type + " n° " + doc.numero;
        g.drawString(pied, 0, (int) hauteur - 6);
        String pageTexte = "Page " + numero + " / " + nbPages;
        g.drawString(pageTexte, (int) (largeur - g.getFontMetrics().stringWidth(pageTexte)), (int) hauteur - 6);
    }

    private int enTetePlateforme(Graphics2D g, double largeur, int y) {
        g.setColor(VERT);
        g.fillRect(0, y, (int) largeur, 34);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        g.drawString("PLACE DE MARCHÉ MULTI-VENDEURS", 10, y + 22);
        g.setFont(new Font("SansSerif", Font.PLAIN, 9));
        String adresse = "ISEP Amadou Trawaré — Diamniadio, Sénégal";
        g.drawString(adresse, (int) (largeur - g.getFontMetrics().stringWidth(adresse) - 10), y + 21);
        return y + 46;
    }

    private int titreDocument(Graphics2D g, double largeur, int y) {
        g.setColor(VERT);
        g.setFont(new Font("SansSerif", Font.BOLD, 20));
        g.drawString(doc.type, 0, y + 18);
        g.setFont(new Font("SansSerif", Font.PLAIN, 11));
        g.setColor(Color.DARK_GRAY);
        String droite = "N° " + doc.numero + "   |   Date : " + doc.date;
        g.drawString(droite, (int) (largeur - g.getFontMetrics().stringWidth(droite)), y + 18);
        g.setColor(new Color(0xE8, 0xA3, 0x17));
        g.setStroke(new BasicStroke(2f));
        g.drawLine(0, y + 26, (int) largeur, y + 26);
        return y + 36;
    }

    private int blocs(Graphics2D g, double largeur, int y) {
        int colonnes = Math.max(1, Math.min(2, doc.blocs.size()));
        double largeurColonne = largeur / colonnes;
        int[] ys = new int[colonnes];
        java.util.Arrays.fill(ys, y);
        int index = 0;
        for (DocumentCommercial.Bloc bloc : doc.blocs) {
            int col = index % colonnes;
            int x = (int) (col * largeurColonne);
            int yy = ys[col];
            g.setColor(VERT);
            g.setFont(new Font("SansSerif", Font.BOLD, 11));
            g.drawString(bloc.titre().toUpperCase(), x, yy + 12);
            g.setColor(Color.BLACK);
            g.setFont(new Font("SansSerif", Font.PLAIN, 10));
            int ligne = 0;
            for (String texte : bloc.lignes()) {
                g.drawString(couper(g, texte, (int) largeurColonne - 12), x, yy + 28 + ligne * 15);
                ligne++;
            }
            ys[col] = yy + 20 + bloc.lignes().size() * 15 + 8;
            index++;
        }
        int max = y;
        for (int v : ys) {
            max = Math.max(max, v);
        }
        return max + 12;
    }

    private int tableau(Graphics2D g, double largeur, int y, Page page) {
        double somme = 0;
        for (double d : doc.largeurs) {
            somme += d;
        }
        int n = doc.colonnes.size();
        int[] x = new int[n + 1];
        double cumul = 0;
        for (int i = 0; i < n; i++) {
            x[i] = (int) (cumul / somme * largeur);
            cumul += doc.largeurs.get(i);
        }
        x[n] = (int) largeur;

        g.setColor(VERT);
        g.fillRect(0, y, (int) largeur, HAUTEUR_LIGNE);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 10));
        for (int i = 0; i < n; i++) {
            cellule(g, doc.colonnes.get(i), x[i], x[i + 1], y, doc.alignementDroite.get(i));
        }
        y += HAUTEUR_LIGNE;

        g.setFont(new Font("SansSerif", Font.PLAIN, 10));
        for (int r = page.debut(); r < page.fin(); r++) {
            if ((r - page.debut()) % 2 == 1) {
                g.setColor(new Color(0xF1, 0xF5, 0xF4));
                g.fillRect(0, y, (int) largeur, HAUTEUR_LIGNE);
            }
            g.setColor(Color.BLACK);
            String[] cellules = doc.lignes.get(r);
            for (int i = 0; i < n && i < cellules.length; i++) {
                cellule(g, cellules[i], x[i], x[i + 1], y, doc.alignementDroite.get(i));
            }
            y += HAUTEUR_LIGNE;
        }
        g.setColor(Color.LIGHT_GRAY);
        g.setStroke(new BasicStroke(0.7f));
        g.drawLine(0, y, (int) largeur, y);
        return y;
    }

    private void cellule(Graphics2D g, String texte, int x0, int x1, int y, boolean droite) {
        String t = couper(g, texte == null ? "" : texte, x1 - x0 - 8);
        FontMetrics fm = g.getFontMetrics();
        int x = droite ? x1 - 4 - fm.stringWidth(t) : x0 + 4;
        g.drawString(t, x, y + HAUTEUR_LIGNE - 5);
    }

    private void totaux(Graphics2D g, double largeur, int y) {
        int xLibelle = (int) (largeur * 0.55);
        int ligne = 0;
        g.setFont(new Font("SansSerif", Font.BOLD, 11));
        for (String[] t : doc.totaux) {
            boolean dernier = ligne == doc.totaux.size() - 1;
            if (dernier) {
                g.setColor(new Color(0xE3, 0xF1, 0xEE));
                g.fillRect(xLibelle - 6, y + ligne * 18 - 12, (int) largeur - xLibelle + 6, 18);
            }
            g.setColor(Color.BLACK);
            g.drawString(t[0], xLibelle, y + ligne * 18);
            g.drawString(t[1], (int) (largeur - g.getFontMetrics().stringWidth(t[1]) - 4), y + ligne * 18);
            ligne++;
        }
        g.setFont(new Font("SansSerif", Font.ITALIC, 9));
        g.setColor(Color.DARK_GRAY);
        int yNotes = y + doc.totaux.size() * 18 + 10;
        for (String note : doc.notes) {
            g.drawString(couper(g, note, (int) largeur), 0, yNotes);
            yNotes += 14;
        }
    }

    private String couper(Graphics2D g, String texte, int largeurMax) {
        FontMetrics fm = g.getFontMetrics();
        if (fm.stringWidth(texte) <= largeurMax) {
            return texte;
        }
        String s = texte;
        while (s.length() > 1 && fm.stringWidth(s + "…") > largeurMax) {
            s = s.substring(0, s.length() - 1);
        }
        return s + "…";
    }
}
