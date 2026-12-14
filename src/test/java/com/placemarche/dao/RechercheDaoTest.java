package com.placemarche.dao;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Sécurité de la recherche : la saisie ne peut pas injecter d'opérateurs FULLTEXT ni de jokers LIKE. */
class RechercheDaoTest {

    @Test
    void la_saisie_est_transformee_en_termes_fulltext_surs() {
        assertEquals("+casserole* +inox*", RechercheDaoJdbc.termesFulltext("casserole inox"));
        assertEquals("+Tefal*", RechercheDaoJdbc.termesFulltext("  Tefal  "));
    }

    @Test
    void les_operateurs_fulltext_sont_neutralises() {
        assertEquals("+casserole* +tefal*", RechercheDaoJdbc.termesFulltext("+casserole -(tefal) \"*\" @ ~"));
        assertNull(RechercheDaoJdbc.termesFulltext("a b"));        // mots trop courts : repli sur LIKE
        assertNull(RechercheDaoJdbc.termesFulltext("-+*()\"<>~@"));
    }

    @Test
    void les_jokers_like_sont_echappes() {
        assertEquals("100\\%", RechercheDaoJdbc.echapperLike("100%"));
        assertEquals("a\\_b", RechercheDaoJdbc.echapperLike("a_b"));
        assertEquals("c\\\\d", RechercheDaoJdbc.echapperLike("c\\d"));
    }
}
