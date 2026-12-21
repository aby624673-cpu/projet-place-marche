package com.placemarche.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class FormatsTest {

    @Test
    void les_montants_sont_formates_en_fcfa_avec_separateur_de_milliers() {
        assertEquals("12 500 FCFA", Formats.montant(new BigDecimal("12500.00")));
        assertEquals("1 250 000 FCFA", Formats.montant(new BigDecimal("1250000")));
        assertEquals("99,50 FCFA", Formats.montant(new BigDecimal("99.5")));
    }

    @Test
    void les_dates_sont_au_format_jj_mm_aaaa() {
        assertEquals("05/12/2026", Formats.date(LocalDate.of(2026, 12, 5)));
        assertEquals(LocalDate.of(2026, 12, 15), Formats.lireDate("15/12/2026"));
    }

    @Test
    void la_saisie_d_un_montant_tolere_espaces_et_virgule() {
        assertEquals(new BigDecimal("12500.50"), Formats.lireMontant("12 500,50"));
        assertThrows(NumberFormatException.class, () -> Formats.lireMontant("douze"));
    }
}
