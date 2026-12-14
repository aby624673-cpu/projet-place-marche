package com.placemarche.service;

import com.placemarche.modele.StatutPaiement;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Year;

import static org.junit.jupiter.api.Assertions.*;

/** EF-20, EF-21, RG-10 : le simulateur respecte l'interface de la passerelle. */
class PasserelleSimuleeTest {

    private final PasserelleSimulee passerelle = new PasserelleSimulee();
    private final int anneeValide = Year.now().getValue() + 2;

    private PasserellePaiement.Carte carte(String numero) {
        return new PasserellePaiement.Carte(numero, "Test", 12, anneeValide, "123");
    }

    @Test
    void ef20_la_carte_de_test_est_acceptee() {
        var t = passerelle.debiter("T1", new BigDecimal("5000"), carte("4242 4242 4242 4242"));
        assertEquals(StatutPaiement.REUSSI, t.statut());
    }

    @Test
    void ef20_la_carte_refusee_echoue() {
        var t = passerelle.debiter("T2", new BigDecimal("5000"), carte(PasserelleSimulee.CARTE_REFUSEE));
        assertEquals(StatutPaiement.ECHOUE, t.statut());
    }

    @Test
    void une_carte_invalide_ou_expiree_est_refusee() {
        assertEquals(StatutPaiement.ECHOUE, passerelle.debiter("T3", BigDecimal.TEN, carte("1234567890123456")).statut());
        var expiree = new PasserellePaiement.Carte("4242424242424242", "Test", 1, 2020, "123");
        assertEquals(StatutPaiement.ECHOUE, passerelle.debiter("T4", BigDecimal.TEN, expiree).statut());
        var cvv = new PasserellePaiement.Carte("4242424242424242", "Test", 12, anneeValide, "12");
        assertEquals(StatutPaiement.ECHOUE, passerelle.debiter("T5", BigDecimal.TEN, cvv).statut());
    }

    @Test
    void rg10_un_meme_identifiant_ne_debite_qu_une_fois() {
        var premier = passerelle.debiter("T6", new BigDecimal("1000"), carte("4242424242424242"));
        var second = passerelle.debiter("T6", new BigDecimal("9999"), carte("4242424242424242"));
        assertSame(premier, second);
        assertEquals(new BigDecimal("1000"), passerelle.consulter("T6").montant());
    }

    @Test
    void ef21_la_consultation_donne_le_statut_de_la_transaction() {
        passerelle.debiter("T7", BigDecimal.TEN, carte("4242424242424242"));
        assertEquals(StatutPaiement.REUSSI, passerelle.consulter("T7").statut());
        assertEquals(StatutPaiement.ECHOUE, passerelle.consulter("inconnue").statut());
    }

    @Test
    void ef24_le_remboursement_est_total_et_idempotent() {
        passerelle.debiter("T8", new BigDecimal("2500"), carte("4242424242424242"));
        assertEquals(StatutPaiement.REMBOURSE, passerelle.rembourser("T8").statut());
        assertEquals(StatutPaiement.REMBOURSE, passerelle.rembourser("T8").statut());
        assertEquals(StatutPaiement.ECHOUE, passerelle.rembourser("inconnue").statut());
    }

    @Test
    void les_donnees_de_carte_ne_sont_jamais_affichees() {
        assertFalse(carte("4242424242424242").toString().contains("4242"));
    }
}
