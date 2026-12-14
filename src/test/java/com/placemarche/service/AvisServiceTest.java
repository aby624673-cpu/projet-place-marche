package com.placemarche.service;

import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.Commande;
import com.placemarche.modele.LigneVue;
import com.placemarche.modele.ValidationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

/** EF-28 et RG-14 (nécessite MySQL). */
class AvisServiceTest {

    private Fixtures f;

    @BeforeEach
    void preparer() throws SQLException {
        f = new Fixtures();
    }

    @AfterEach
    void nettoyer() throws SQLException {
        f.close();
    }

    @Test
    void rg14_un_avis_n_est_possible_qu_apres_livraison_et_une_seule_fois() {
        var v = f.vendeur();
        var c = f.client();
        Commande commande = f.commander(c, f.nouvelleOffre(v, 5, "1000"));
        f.s.paiements.payer(c.utilisateur(), commande.getId(), f.carteValide());
        long sc = f.s.commandes.detail(c.utilisateur(), commande.getId()).getSousCommandes().get(0).getId();
        LigneVue ligne = f.s.consultation.lignesDeMaCommande(c.utilisateur(), commande.getId()).get(0);

        // pas encore livré
        assertThrows(ValidationException.class, () -> f.s.avis.donner(c.utilisateur(), ligne.ligneId(), 5, "Super"));

        f.s.expeditions.commencerPreparation(v.utilisateur(), sc);
        f.s.expeditions.expedier(v.utilisateur(), sc, "DHL", "SUIVI-" + System.nanoTime());
        for (int i = 0; i < 3; i++) {
            f.s.expeditions.avancerSuivi(v.utilisateur(), sc);
        }

        assertEquals(5, f.s.avis.donner(c.utilisateur(), ligne.ligneId(), 5, "Très bien").note());
        assertThrows(ValidationException.class, () -> f.s.avis.donner(c.utilisateur(), ligne.ligneId(), 4, "Encore"));
        assertTrue(f.s.avis.lignesDejaNotees(c.utilisateur()).contains(ligne.ligneId()));
        assertEquals(1, f.s.avis.avisDuProduit(ligne.produitId(), 1, 10).size());
        // la note moyenne apparaît sur la fiche produit
        assertEquals(1, f.s.recherche.fiche(ligne.produitId()).nbAvis());
    }

    @Test
    void ef28_la_note_doit_etre_comprise_entre_1_et_5_et_l_avis_est_personnel() {
        var v = f.vendeur();
        var c = f.client();
        Commande commande = f.commander(c, f.nouvelleOffre(v, 5, "1000"));
        f.s.paiements.payer(c.utilisateur(), commande.getId(), f.carteValide());
        LigneVue ligne = f.s.consultation.lignesDeMaCommande(c.utilisateur(), commande.getId()).get(0);

        assertThrows(ValidationException.class, () -> f.s.avis.donner(c.utilisateur(), ligne.ligneId(), 0, null));
        assertThrows(ValidationException.class, () -> f.s.avis.donner(c.utilisateur(), ligne.ligneId(), 6, null));
        assertThrows(AccesRefuseException.class, () -> f.s.avis.donner(f.client().utilisateur(), ligne.ligneId(), 3, null));
    }
}
