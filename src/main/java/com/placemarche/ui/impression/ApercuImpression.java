package com.placemarche.ui.impression;

import com.placemarche.ui.Messages;
import com.placemarche.ui.Taches;
import com.placemarche.ui.Theme;

import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.PrinterJob;

/** Aperçu avant impression (obligatoire) : pages rendues à l'écran, puis impression ou « Microsoft Print to PDF ». */
public class ApercuImpression extends JDialog {

    private static final double ECHELLE = 1.35;

    private final DocumentCommercial document;
    private final ImpressionDocument impression;
    private final PageFormat format = formatA4();
    private final JLabel page = new JLabel();
    private final JLabel indicateur = new JLabel("", SwingConstants.CENTER);
    private int courante;

    public static void afficher(Component parent, DocumentCommercial document) {
        Window fenetre = parent == null ? null : javax.swing.SwingUtilities.getWindowAncestor(parent);
        new ApercuImpression(fenetre, document).setVisible(true);
    }

    private ApercuImpression(Window parent, DocumentCommercial document) {
        super(parent, "Aperçu avant impression — " + document.type, ModalityType.APPLICATION_MODAL);
        this.document = document;
        this.impression = new ImpressionDocument(document);

        page.setHorizontalAlignment(SwingConstants.CENTER);
        JPanel centre = new JPanel(new BorderLayout());
        centre.setBackground(new Color(0x80, 0x88, 0x86));
        centre.setBorder(Theme.marge(12));
        centre.add(page, BorderLayout.CENTER);

        JButton precedent = Theme.bouton("◀ Précédente", () -> aller(courante - 1));
        JButton suivant = Theme.bouton("Suivante ▶", () -> aller(courante + 1));
        JButton imprimer = Theme.boutonPrincipal("Imprimer / Enregistrer en PDF…", this::imprimer);
        JButton fermer = Theme.bouton("Fermer", this::dispose);

        JPanel barre = new JPanel();
        barre.add(precedent);
        barre.add(indicateur);
        barre.add(suivant);
        barre.add(imprimer);
        barre.add(fermer);

        setLayout(new BorderLayout());
        add(new JScrollPane(centre), BorderLayout.CENTER);
        add(barre, BorderLayout.SOUTH);
        setSize(820, 900);
        setLocationRelativeTo(parent);
        aller(0);
    }

    private void aller(int index) {
        int total = impression.nombrePages(format);
        courante = Math.max(0, Math.min(total - 1, index));
        int l = (int) (format.getWidth() * ECHELLE);
        int h = (int) (format.getHeight() * ECHELLE);
        BufferedImage image = new BufferedImage(l, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, l, h);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.scale(ECHELLE, ECHELLE);
            impression.print(g, format, courante);
        } catch (Exception e) {
            Messages.erreur(this, e);
        } finally {
            g.dispose();
        }
        page.setIcon(new ImageIcon(image));
        indicateur.setText("Page " + (courante + 1) + " / " + total);
    }

    // L'impression elle-même est lancée hors du thread graphique
    private void imprimer() {
        Taches.lancer(this, () -> {
            PrinterJob job = PrinterJob.getPrinterJob();
            job.setJobName(document.nomFichierSuggere);
            job.setPrintable(impression, format);
            // Le dialogue d'impression propose aussi l'imprimante virtuelle (Microsoft Print to PDF, CUPS-PDF)
            if (!job.printDialog()) {
                return Boolean.FALSE;
            }
            job.print();
            return Boolean.TRUE;
        }, envoye -> {
            if (envoye) {
                Messages.info(this, "Document envoyé à l'imprimante.");
            }
        });
    }

    static PageFormat formatA4() {
        Paper papier = new Paper();
        papier.setSize(595.28, 841.89);
        papier.setImageableArea(36, 30, 523.28, 781.89);
        PageFormat pf = new PageFormat();
        pf.setPaper(papier);
        pf.setOrientation(PageFormat.PORTRAIT);
        return pf;
    }
}
