package com.placemarche.service;

import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.ValidationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

/** « Paramétrer les commissions » et relevé vendeur : EF-22, EF-23, RG-08, RG-09 (nécessite MySQL). */
class ParametrageServiceTest {

    private Fixtures f;
    private BigDecimal tauxInitial;

    @BeforeEach
    void preparer() throws SQLException {
        f = new Fixtures();
        tauxInitial = f.s.parametrage.tauxParDefaut();
    }

    @AfterEach
    void nettoyer() throws SQLException {
        f.s.parametrage.definirTauxParDefaut(f.admin, tauxInitial);
        f.close();
    }

    @Test
    void seul_l_administrateur_parametre_les_commissions() {
        var v = f.vendeur();
        assertThrows(AccesRefuseException.class, () -> f.s.parametrage.definirTauxParDefaut(v.utilisateur(), new BigDecimal("0.05")));
        assertThrows(AccesRefuseException.class, () -> f.s.parametrage.definirTauxBoutique(v.utilisateur(), v.boutique().getId(), BigDecimal.ZERO));
    }

    @Test
    void les_taux_hors_bornes_sont_refuses() {
        assertThrows(ValidationException.class, () -> f.s.parametrage.definirTauxParDefaut(f.admin, new BigDecimal("1.5")));
        assertThrows(ValidationException.class, () -> f.s.parametrage.definirTauxParDefaut(f.admin, new BigDecimal("-0.1")));
        assertThrows(ValidationException.class, () -> f.s.parametrage.definirTauxParDefaut(f.admin, null));
    }

    @Test
    void rg08_ef22_le_taux_applique_suit_l_ordre_vendeur_puis_categorie_puis_defaut() {
        var v = f.vendeur();
        var c = f.client();
        f.s.parametrage.definirTauxParDefaut(f.admin, new BigDecimal("0.20"));
        var offre = f.nouvelleOffre(v, 10, "1000");

        var commande = f.commander(c, offre);
        assertEquals(0, new BigDecimal("200.00").compareTo(
                f.s.commandes.detail(c.utilisateur(), commande.getId()).getSousCommandes().get(0).getTotalCommission()));

        f.s.parametrage.definirTauxBoutique(f.admin, v.boutique().getId(), new BigDecimal("0.05"));   // le vendeur gagne
        var commande2 = f.commander(c, offre);
        assertEquals(0, new BigDecimal("50.00").compareTo(
                f.s.commandes.detail(c.utilisateur(), commande2.getId()).getSousCommandes().get(0).getTotalCommission()));
    }

    @Test
    void ef23_le_releve_donne_brut_commissions_et_net_du_vendeur_connecte_seulement() {
        var v = f.vendeur();
        var autre = f.vendeur();
        var c = f.client();
        f.s.parametrage.definirTauxParDefaut(f.admin, new BigDecimal("0.10"));
        var commande = f.commander(c, f.nouvelleOffre(v, 10, "10000"));
        f.s.paiements.payer(c.utilisateur(), commande.getId(), f.carteValide());

        var releve = f.s.releves.releve(v.utilisateur(), v.boutique().getId(),
                java.time.LocalDate.now().minusDays(1), java.time.LocalDate.now());
        assertEquals(0, new BigDecimal("10000").compareTo(releve.brut()));
        assertEquals(0, new BigDecimal("1000").compareTo(releve.commissions()));
        assertEquals(0, new BigDecimal("9000").compareTo(releve.net()));

        assertThrows(AccesRefuseException.class, () -> f.s.releves.releve(autre.utilisateur(), v.boutique().getId(),
                java.time.LocalDate.now(), java.time.LocalDate.now()));
        assertThrows(ValidationException.class, () -> f.s.releves.releve(v.utilisateur(), v.boutique().getId(),
                java.time.LocalDate.now(), java.time.LocalDate.now().minusDays(3)));
    }

    @Test
    void ef31_les_tableaux_de_bord_sont_reserves_a_leur_role() {
        var v = f.vendeur();
        assertNotNull(f.s.releves.tableauBordAdmin(f.admin));
        assertNotNull(f.s.releves.tableauBordVendeur(v.utilisateur(), v.boutique().getId()));
        assertThrows(AccesRefuseException.class, () -> f.s.releves.tableauBordAdmin(v.utilisateur()));
        assertThrows(AccesRefuseException.class, () -> f.s.releves.tableauBordVendeur(f.admin, v.boutique().getId()));
    }
}
