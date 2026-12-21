package com.placemarche.service;

import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.Commande;
import com.placemarche.modele.Offre;
import com.placemarche.modele.StatutCommande;
import com.placemarche.modele.StatutSousCommande;
import com.placemarche.modele.StatutSuivi;
import com.placemarche.modele.ValidationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

/** Module G : EF-25 à EF-27, EF-32, RG-12, RG-13, RG-15 (nécessite MySQL). */
class ExpeditionServiceTest {

    private Fixtures f;

    @BeforeEach
    void preparer() throws SQLException {
        f = new Fixtures();
    }

    @AfterEach
    void nettoyer() throws SQLException {
        f.close();
    }

    private Commande commandePayee(Fixtures.Client c, Offre... offres) {
        Commande commande = f.commander(c, offres);
        f.s.paiements.payer(c.utilisateur(), commande.getId(), f.carteValide());
        return f.s.commandes.detail(c.utilisateur(), commande.getId());
    }

    private StatutSousCommande statut(Fixtures.Client c, long commandeId, long sousCommandeId) {
        return f.s.commandes.detail(c.utilisateur(), commandeId).getSousCommandes().stream()
                .filter(sc -> sc.getId() == sousCommandeId).findFirst().orElseThrow().getStatut();
    }

    @Test
    void rg13_les_etapes_de_la_sous_commande_s_enchainent_dans_l_ordre() {
        var v = f.vendeur();
        var c = f.client();
        Commande commande = commandePayee(c, f.nouvelleOffre(v, 5, "1000"));
        long sc = commande.getSousCommandes().get(0).getId();

        // pas d'expédition sans préparation
        assertThrows(ValidationException.class, () -> f.s.expeditions.expedier(v.utilisateur(), sc, "DHL", "SUIVI-AAA1"));
        f.s.expeditions.commencerPreparation(v.utilisateur(), sc);
        assertThrows(ValidationException.class, () -> f.s.expeditions.commencerPreparation(v.utilisateur(), sc));
        f.s.expeditions.expedier(v.utilisateur(), sc, "DHL", "SUIVI-" + System.nanoTime());
        assertEquals(StatutSousCommande.EXPEDIEE, statut(c, commande.getId(), sc));
    }

    @Test
    void rg15_un_vendeur_ne_traite_que_les_sous_commandes_de_sa_boutique() {
        var proprietaire = f.vendeur();
        var autre = f.vendeur();
        var c = f.client();
        Commande commande = commandePayee(c, f.nouvelleOffre(proprietaire, 5, "1000"));
        long sc = commande.getSousCommandes().get(0).getId();

        assertThrows(AccesRefuseException.class, () -> f.s.expeditions.commencerPreparation(autre.utilisateur(), sc));
        assertThrows(AccesRefuseException.class, () -> f.s.consultation.bonDePreparation(autre.utilisateur(), sc));
        assertThrows(AccesRefuseException.class, () -> f.s.expeditions.suivi(f.client().utilisateur(), sc));
    }

    @Test
    void ef26_ef27_rg12_la_commande_multi_vendeurs_est_livree_quand_tous_les_colis_le_sont() {
        var v1 = f.vendeur();
        var v2 = f.vendeur();
        var c = f.client();
        Commande commande = commandePayee(c, f.nouvelleOffre(v1, 5, "1000"), f.nouvelleOffre(v2, 5, "2000"));
        assertEquals(2, commande.getSousCommandes().size());
        long sc1 = commande.getSousCommandes().stream().filter(s -> s.getBoutiqueId() == v1.boutique().getId())
                .findFirst().orElseThrow().getId();
        long sc2 = commande.getSousCommandes().stream().filter(s -> s.getBoutiqueId() == v2.boutique().getId())
                .findFirst().orElseThrow().getId();

        f.s.expeditions.commencerPreparation(v1.utilisateur(), sc1);
        f.s.expeditions.expedier(v1.utilisateur(), sc1, "DHL", "SUIVI-" + System.nanoTime());
        for (int i = 0; i < 3; i++) {                         // EXPEDIEE, EN_TRANSIT, LIVREE
            f.s.expeditions.avancerSuivi(v1.utilisateur(), sc1);
        }
        assertEquals(StatutSousCommande.LIVREE, statut(c, commande.getId(), sc1));
        assertEquals(StatutCommande.PAYEE, f.s.commandes.detail(c.utilisateur(), commande.getId()).getStatut());

        f.s.expeditions.commencerPreparation(v2.utilisateur(), sc2);
        f.s.expeditions.expedier(v2.utilisateur(), sc2, "UPS", "SUIVI-" + System.nanoTime());
        for (int i = 0; i < 3; i++) {
            f.s.expeditions.avancerSuivi(v2.utilisateur(), sc2);
        }
        assertEquals(StatutCommande.LIVREE, f.s.commandes.detail(c.utilisateur(), commande.getId()).getStatut());

        // EF-27 : le client consulte l'historique daté du colis
        var suivi = f.s.expeditions.suivi(c.utilisateur(), sc1).orElseThrow();
        assertEquals(4, suivi.evenements().size());
        assertEquals(StatutSuivi.LIVREE, suivi.evenements().get(3).statut());
        assertThrows(ValidationException.class, () -> f.s.expeditions.avancerSuivi(v1.utilisateur(), sc1));
    }

    @Test
    void ef26_le_transporteur_ne_peut_pas_sauter_d_evenement() {
        var v = f.vendeur();
        var c = f.client();
        Commande commande = commandePayee(c, f.nouvelleOffre(v, 5, "1000"));
        long sc = commande.getSousCommandes().get(0).getId();
        String suivi = "SUIVI-" + System.nanoTime();
        f.s.expeditions.commencerPreparation(v.utilisateur(), sc);
        f.s.expeditions.expedier(v.utilisateur(), sc, "DHL", suivi);

        assertThrows(ValidationException.class, () -> f.s.expeditions.mettreAJourSuivi(suivi, StatutSuivi.LIVREE, "trop tôt"));
        f.s.expeditions.mettreAJourSuivi(suivi, StatutSuivi.EXPEDIEE, "pris en charge");
        f.s.expeditions.mettreAJourSuivi(suivi, StatutSuivi.EN_TRANSIT, "en route");
        f.s.expeditions.mettreAJourSuivi(suivi, StatutSuivi.ECHEC, "absent");
        f.s.expeditions.mettreAJourSuivi(suivi, StatutSuivi.EN_TRANSIT, "nouvelle tentative");
        f.s.expeditions.mettreAJourSuivi(suivi, StatutSuivi.LIVREE, "livré");
        assertEquals(StatutSousCommande.LIVREE, statut(c, commande.getId(), sc));
    }

    @Test
    void ef25_le_numero_de_suivi_est_unique_et_valide() {
        var v = f.vendeur();
        var c = f.client();
        Commande a = commandePayee(c, f.nouvelleOffre(v, 5, "1000"));
        Commande b = commandePayee(c, f.nouvelleOffre(v, 5, "1000"));
        long sca = a.getSousCommandes().get(0).getId();
        long scb = b.getSousCommandes().get(0).getId();
        f.s.expeditions.commencerPreparation(v.utilisateur(), sca);
        f.s.expeditions.commencerPreparation(v.utilisateur(), scb);
        String numero = "SUIVI-" + System.nanoTime();
        f.s.expeditions.expedier(v.utilisateur(), sca, "DHL", numero);

        assertThrows(ValidationException.class, () -> f.s.expeditions.expedier(v.utilisateur(), scb, "DHL", numero));
        assertThrows(ValidationException.class, () -> f.s.expeditions.expedier(v.utilisateur(), scb, "DHL", "x';--"));
        assertThrows(ValidationException.class, () -> f.s.expeditions.expedier(v.utilisateur(), scb, " ", "SUIVI-OK12"));
    }

    @Test
    void ef32_la_facture_n_est_disponible_qu_apres_paiement_et_pour_son_proprietaire() {
        var v = f.vendeur();
        var c = f.client();
        Offre offre = f.nouvelleOffre(v, 5, "1000");
        Commande commande = f.commander(c, offre);
        assertThrows(ValidationException.class, () -> f.s.consultation.facture(c.utilisateur(), commande.getId()));

        f.s.paiements.payer(c.utilisateur(), commande.getId(), f.carteValide());
        var facture = f.s.consultation.facture(c.utilisateur(), commande.getId());
        assertEquals(1, facture.lignes().size());
        assertNotNull(facture.paiement());
        assertThrows(AccesRefuseException.class, () -> f.s.consultation.facture(f.client().utilisateur(), commande.getId()));
    }

    @Test
    void ef32_l_etiquette_exige_une_expedition_et_le_bon_les_lignes_du_vendeur() {
        var v = f.vendeur();
        var c = f.client();
        Commande commande = commandePayee(c, f.nouvelleOffre(v, 5, "1000"));
        long sc = commande.getSousCommandes().get(0).getId();
        assertThrows(ValidationException.class, () -> f.s.consultation.etiquetteExpedition(v.utilisateur(), sc));
        f.s.expeditions.commencerPreparation(v.utilisateur(), sc);
        f.s.expeditions.expedier(v.utilisateur(), sc, "DHL", "SUIVI-" + System.nanoTime());
        assertNotNull(f.s.consultation.etiquetteExpedition(v.utilisateur(), sc).expedition());
        assertEquals(1, f.s.consultation.bonDePreparation(v.utilisateur(), sc).lignes().size());
    }
}
