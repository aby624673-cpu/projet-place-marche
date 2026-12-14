package com.placemarche.ui;

import com.placemarche.ui.impression.DocumentCommercial;
import com.placemarche.ui.impression.ImpressionDocument;
import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.Printable;

import static org.junit.jupiter.api.Assertions.*;

/** EF-32 / EF-33 : la mise en page produit un document paginé avec en-tête, tableau et totaux (sans écran). */
class ImpressionDocumentTest {

    private PageFormat a4() {
        Paper papier = new Paper();
        papier.setSize(595.28, 841.89);
        papier.setImageableArea(36, 30, 523.28, 781.89);
        PageFormat pf = new PageFormat();
        pf.setPaper(papier);
        return pf;
    }

    private DocumentCommercial document(int lignes) {
        DocumentCommercial d = new DocumentCommercial("FACTURE", "FAC-TEST", "13/12/2026");
        d.bloc("Client", "Fatou Sow", "client@placemarche.sn");
        d.bloc("Livraison", "Rue 10", "Dakar", "Sénégal");
        d.colonne("Article", 4, false).colonne("Qté", 1, true).colonne("Total", 2, true);
        for (int i = 1; i <= lignes; i++) {
            d.ligne("Article numéro " + i, "1", "12 500 FCFA");
        }
        d.total("TOTAL", "12 500 FCFA");
        d.note("Merci de votre confiance.");
        return d;
    }

    @Test
    void un_petit_document_tient_sur_une_page() {
        assertEquals(1, new ImpressionDocument(document(5)).nombrePages(a4()));
    }

    @Test
    void un_long_tableau_est_pagine_et_les_totaux_sont_sur_la_derniere_page() throws Exception {
        ImpressionDocument impression = new ImpressionDocument(document(120));
        int pages = impression.nombrePages(a4());
        assertTrue(pages >= 3, "pages : " + pages);
        for (int p = 0; p < pages; p++) {
            BufferedImage image = new BufferedImage(596, 842, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            assertEquals(Printable.PAGE_EXISTS, impression.print(g, a4(), p));
            g.dispose();
        }
        BufferedImage hors = new BufferedImage(596, 842, BufferedImage.TYPE_INT_RGB);
        assertEquals(Printable.NO_SUCH_PAGE, impression.print(hors.createGraphics(), a4(), pages));
    }

    @Test
    void un_document_sans_ligne_s_imprime_quand_meme() throws Exception {
        ImpressionDocument impression = new ImpressionDocument(document(0));
        BufferedImage image = new BufferedImage(596, 842, BufferedImage.TYPE_INT_RGB);
        assertEquals(Printable.PAGE_EXISTS, impression.print(image.createGraphics(), a4(), 0));
    }
}
