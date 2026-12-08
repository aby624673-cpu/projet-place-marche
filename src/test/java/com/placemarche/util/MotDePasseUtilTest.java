package com.placemarche.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MotDePasseUtilTest {

    @Test
    void rg15_le_bon_mot_de_passe_est_accepte() {
        String sel = MotDePasseUtil.genererSel();
        String hash = MotDePasseUtil.hacher("azerty123", sel);
        assertTrue(MotDePasseUtil.verifier("azerty123", sel, hash));
    }

    @Test
    void rg15_un_mauvais_mot_de_passe_est_refuse() {
        String sel = MotDePasseUtil.genererSel();
        String hash = MotDePasseUtil.hacher("azerty123", sel);
        assertFalse(MotDePasseUtil.verifier("autreChose", sel, hash));
    }

    @Test
    void rg15_deux_sels_donnent_deux_hash_differents() {
        String hash1 = MotDePasseUtil.hacher("azerty123", MotDePasseUtil.genererSel());
        String hash2 = MotDePasseUtil.hacher("azerty123", MotDePasseUtil.genererSel());
        assertNotEquals(hash1, hash2);
    }
}
