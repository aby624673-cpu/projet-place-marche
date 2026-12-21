package com.placemarche.service;

import com.placemarche.modele.Commande;
import com.placemarche.modele.StatutCommande;
import com.placemarche.modele.StatutSousCommande;
import com.placemarche.modele.StatutSuivi;
import com.placemarche.modele.SousCommande;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** RG-12 et RG-13, EF-26 : règles pures (sans base de données). */
class SuiviEtTransitionsTest {

    @Test
    void rg13_seule_la_progression_dans_l_ordre_est_acceptee() {
        SousCommande sc = new SousCommande(1);
        sc.setStatut(StatutSousCommande.EN_ATTENTE);
        sc.changerStatut(StatutSousCommande.PAYEE);
        sc.changerStatut(StatutSousCommande.EN_PREPARATION);
        sc.changerStatut(StatutSousCommande.EXPEDIEE);
        sc.changerStatut(StatutSousCommande.LIVREE);
        assertEquals(StatutSousCommande.LIVREE, sc.getStatut());
    }

    @Test
    void rg13_on_ne_saute_pas_d_etape_et_on_ne_recule_pas() {
        SousCommande sc = new SousCommande(1);
        sc.setStatut(StatutSousCommande.PAYEE);
        assertThrows(IllegalStateException.class, () -> sc.changerStatut(StatutSousCommande.EXPEDIEE));
        assertThrows(IllegalStateException.class, () -> sc.changerStatut(StatutSousCommande.LIVREE));
        sc.setStatut(StatutSousCommande.EXPEDIEE);
        assertThrows(IllegalStateException.class, () -> sc.changerStatut(StatutSousCommande.EN_PREPARATION));
        sc.setStatut(StatutSousCommande.LIVREE);
        assertThrows(IllegalStateException.class, () -> sc.changerStatut(StatutSousCommande.PAYEE));
    }

    @Test
    void rg12_la_commande_est_livree_quand_toutes_ses_sous_commandes_le_sont() {
        Commande commande = new Commande("CMD-TEST", 1, 1);
        commande.setStatut(StatutCommande.PAYEE);
        SousCommande a = new SousCommande(1);
        SousCommande b = new SousCommande(2);
        a.setStatut(StatutSousCommande.LIVREE);
        b.setStatut(StatutSousCommande.EXPEDIEE);
        commande.getSousCommandes().add(a);
        commande.getSousCommandes().add(b);
        commande.recalculerStatut();
        assertEquals(StatutCommande.PAYEE, commande.getStatut());
        b.setStatut(StatutSousCommande.LIVREE);
        commande.recalculerStatut();
        assertEquals(StatutCommande.LIVREE, commande.getStatut());
    }

    @Test
    void ef26_les_evenements_de_suivi_suivent_l_ordre_du_transport() {
        assertTrue(ExpeditionService.suiviAutorise(StatutSuivi.PREPAREE, StatutSuivi.EXPEDIEE));
        assertTrue(ExpeditionService.suiviAutorise(StatutSuivi.EXPEDIEE, StatutSuivi.EN_TRANSIT));
        assertTrue(ExpeditionService.suiviAutorise(StatutSuivi.EN_TRANSIT, StatutSuivi.LIVREE));
        assertTrue(ExpeditionService.suiviAutorise(StatutSuivi.EN_TRANSIT, StatutSuivi.ECHEC));
        assertTrue(ExpeditionService.suiviAutorise(StatutSuivi.ECHEC, StatutSuivi.EN_TRANSIT));
        assertFalse(ExpeditionService.suiviAutorise(StatutSuivi.PREPAREE, StatutSuivi.LIVREE));
        assertFalse(ExpeditionService.suiviAutorise(StatutSuivi.LIVREE, StatutSuivi.EN_TRANSIT));
        assertFalse(ExpeditionService.suiviAutorise(StatutSuivi.EXPEDIEE, StatutSuivi.PREPAREE));
    }

    @Test
    void ef26_le_transporteur_simule_mene_le_colis_jusqu_a_la_livraison() {
        TransporteurSimule transporteur = new TransporteurSimule();
        StatutSuivi courant = StatutSuivi.PREPAREE;
        int etapes = 0;
        while (true) {
            var suivant = transporteur.prochainEvenement("N1", courant);
            if (suivant.isEmpty()) {
                break;
            }
            assertTrue(ExpeditionService.suiviAutorise(courant, suivant.get().statut()));
            courant = suivant.get().statut();
            assertTrue(++etapes < 10);
        }
        assertEquals(StatutSuivi.LIVREE, courant);
    }

    @Test
    void le_transporteur_peut_simuler_un_echec_puis_une_nouvelle_tentative() {
        TransporteurSimule toujoursEchec = new TransporteurSimule(1.0, new Random(1));
        assertEquals(StatutSuivi.ECHEC, toujoursEchec.prochainEvenement("N", StatutSuivi.EN_TRANSIT).get().statut());
        assertEquals(StatutSuivi.EN_TRANSIT, toujoursEchec.prochainEvenement("N", StatutSuivi.ECHEC).get().statut());
    }
}
