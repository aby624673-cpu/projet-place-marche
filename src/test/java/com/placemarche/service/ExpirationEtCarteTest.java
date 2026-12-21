package com.placemarche.service;

import com.placemarche.modele.EtatOffre;
import com.placemarche.modele.Offre;
import com.placemarche.modele.StatutPaiement;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** Date d'expiration des produits et carte sans date d'expiration (sans base de données). */
class ExpirationEtCarteTest {

    private Offre offre(LocalDate expiration) {
        Offre o = new Offre(1, 1, EtatOffre.NEUF, new BigDecimal("1000"), 10, 2);
        o.setDateExpiration(expiration);
        return o;
    }

    @Test
    void un_produit_sans_date_n_expire_jamais() {
        assertFalse(offre(null).isExpiree());
        assertFalse(offre(null).expireBientot(7));
    }

    @Test
    void un_produit_est_expire_a_partir_de_sa_date_d_expiration() {
        assertTrue(offre(LocalDate.now()).isExpiree());
        assertTrue(offre(LocalDate.now().minusDays(3)).isExpiree());
        assertFalse(offre(LocalDate.now().plusDays(1)).isExpiree());
    }

    @Test
    void les_produits_qui_expirent_bientot_sont_signales() {
        assertTrue(offre(LocalDate.now().plusDays(5)).expireBientot(7));
        assertFalse(offre(LocalDate.now().plusDays(30)).expireBientot(7));
        assertFalse(offre(LocalDate.now().minusDays(1)).expireBientot(7));   // déjà expiré, pas « bientôt »
    }

    @Test
    void la_date_d_expiration_de_la_carte_n_est_plus_obligatoire() {
        PasserelleSimulee passerelle = new PasserelleSimulee();
        var carte = PasserellePaiement.Carte.sansExpiration("4242 4242 4242 4242", "Client", "123");
        assertFalse(carte.expirationFournie());
        assertEquals(StatutPaiement.REUSSI, passerelle.debiter("EXP1", BigDecimal.TEN, carte).statut());
    }

    @Test
    void une_date_fournie_mais_depassee_reste_refusee() {
        PasserelleSimulee passerelle = new PasserelleSimulee();
        var expiree = new PasserellePaiement.Carte("4242424242424242", "Client", 1, 2020, "123");
        assertEquals(StatutPaiement.ECHOUE, passerelle.debiter("EXP2", BigDecimal.TEN, expiree).statut());
    }

    @Test
    void le_cvv_et_le_numero_restent_controles_sans_date() {
        PasserelleSimulee passerelle = new PasserelleSimulee();
        assertEquals(StatutPaiement.ECHOUE, passerelle.debiter("EXP3", BigDecimal.TEN,
                PasserellePaiement.Carte.sansExpiration("4242424242424242", "Client", "12")).statut());
        assertEquals(StatutPaiement.ECHOUE, passerelle.debiter("EXP4", BigDecimal.TEN,
                PasserellePaiement.Carte.sansExpiration("1234567890123456", "Client", "123")).statut());
    }
}
