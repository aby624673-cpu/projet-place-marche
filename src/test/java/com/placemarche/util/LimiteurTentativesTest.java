package com.placemarche.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LimiteurTentativesTest {

    @Test
    void le_compte_est_bloque_apres_le_nombre_maximal_d_echecs() {
        LimiteurTentatives limiteur = new LimiteurTentatives(3, 60_000, 60_000);
        limiteur.enregistrerEchec("a@x.sn");
        limiteur.enregistrerEchec("a@x.sn");
        assertEquals(0, limiteur.secondesRestantes("a@x.sn"));
        limiteur.enregistrerEchec("a@x.sn");
        assertTrue(limiteur.secondesRestantes("a@x.sn") > 0);
        assertEquals(0, limiteur.secondesRestantes("autre@x.sn"));
    }

    @Test
    void une_connexion_reussie_remet_le_compteur_a_zero() {
        LimiteurTentatives limiteur = new LimiteurTentatives(2, 60_000, 60_000);
        limiteur.enregistrerEchec("a@x.sn");
        limiteur.reinitialiser("a@x.sn");
        limiteur.enregistrerEchec("a@x.sn");
        assertEquals(0, limiteur.secondesRestantes("a@x.sn"));
    }

    @Test
    void le_blocage_se_leve_apres_sa_duree() throws InterruptedException {
        LimiteurTentatives limiteur = new LimiteurTentatives(1, 60_000, 50);
        limiteur.enregistrerEchec("a@x.sn");
        assertTrue(limiteur.secondesRestantes("a@x.sn") > 0);
        Thread.sleep(120);
        assertEquals(0, limiteur.secondesRestantes("a@x.sn"));
    }
}
