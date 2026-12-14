package com.placemarche.service;

import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.Commande;
import com.placemarche.modele.Offre;
import com.placemarche.modele.Paiement;
import com.placemarche.modele.StatutCommande;
import com.placemarche.modele.StatutPaiement;
import com.placemarche.modele.ValidationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

/** Module F : EF-14, EF-20, EF-21, EF-24, RG-10, RG-11 (nécessite MySQL avec schema.sql chargé). */
class PaiementServiceTest {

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
    void ef14_le_stock_est_reserve_a_la_commande_puis_decremente_au_paiement() throws SQLException {
        var v = f.vendeur();
        var c = f.client();
        Offre offre = f.nouvelleOffre(v, 10, "1000");
        Commande commande = f.commander(c, offre);
        assertEquals(10, f.stockPhysique(offre.getId()));
        assertEquals(1, f.stockReserve(offre.getId()));

        Paiement paiement = f.s.paiements.payer(c.utilisateur(), commande.getId(), f.carteValide());

        assertEquals(StatutPaiement.REUSSI, paiement.statut());
        assertEquals(9, f.stockPhysique(offre.getId()));
        assertEquals(0, f.stockReserve(offre.getId()));
        assertEquals(StatutCommande.PAYEE, f.s.commandes.detail(c.utilisateur(), commande.getId()).getStatut());
    }

    @Test
    void ef20_une_carte_refusee_laisse_la_commande_en_attente() throws SQLException {
        var v = f.vendeur();
        var c = f.client();
        Offre offre = f.nouvelleOffre(v, 5, "2000");
        Commande commande = f.commander(c, offre);
        var refusee = new PasserellePaiement.Carte(PasserelleSimulee.CARTE_REFUSEE, "Test", 12,
                java.time.Year.now().getValue() + 2, "123");

        assertThrows(ValidationException.class, () -> f.s.paiements.payer(c.utilisateur(), commande.getId(), refusee));

        assertEquals(StatutCommande.EN_ATTENTE, f.s.commandes.detail(c.utilisateur(), commande.getId()).getStatut());
        assertEquals(1, f.stockReserve(offre.getId()));
        // le client peut réessayer avec une bonne carte
        assertEquals(StatutPaiement.REUSSI,
                f.s.paiements.payer(c.utilisateur(), commande.getId(), f.carteValide()).statut());
    }

    @Test
    void rg10_confirmer_deux_fois_la_meme_transaction_n_a_qu_un_effet() throws SQLException {
        var v = f.vendeur();
        var c = f.client();
        Offre offre = f.nouvelleOffre(v, 10, "1500");
        Commande commande = f.commander(c, offre);
        Paiement p = f.s.paiements.payer(c.utilisateur(), commande.getId(), f.carteValide());

        f.s.paiements.confirmer(p.idTransaction());
        f.s.paiements.confirmer(p.idTransaction());

        assertEquals(9, f.stockPhysique(offre.getId()), "le stock ne doit être décrémenté qu'une fois");
        assertEquals(1, f.s.paiements.paiementsDe(c.utilisateur(), commande.getId()).size());
    }

    @Test
    void ef21_une_transaction_inconnue_est_refusee() {
        assertThrows(ValidationException.class, () -> f.s.paiements.confirmer("TXN-INCONNUE"));
    }

    @Test
    void rg06_une_commande_expiree_ne_peut_plus_etre_payee() throws SQLException {
        var v = f.vendeur();
        var c = f.client();
        Offre offre = f.nouvelleOffre(v, 10, "1000");
        Commande commande = f.commander(c, offre);
        f.executer("UPDATE commande SET date_expiration = DATE_SUB(NOW(), INTERVAL 1 MINUTE) WHERE id = ?",
                commande.getId());

        assertThrows(ValidationException.class, () -> f.s.paiements.payer(c.utilisateur(), commande.getId(), f.carteValide()));

        f.s.commandes.expirerCommandesNonPayees();
        assertEquals(0, f.stockReserve(offre.getId()));
    }

    @Test
    void rg11_l_annulation_d_une_commande_payee_rembourse_et_remet_en_stock() throws SQLException {
        var v = f.vendeur();
        var c = f.client();
        Offre offre = f.nouvelleOffre(v, 10, "1000");
        Commande commande = f.commander(c, offre);
        Paiement p = f.s.paiements.payer(c.utilisateur(), commande.getId(), f.carteValide());
        assertEquals(9, f.stockPhysique(offre.getId()));

        f.s.commandes.annuler(c.utilisateur(), commande.getId());

        assertEquals(StatutCommande.ANNULEE, f.s.commandes.detail(c.utilisateur(), commande.getId()).getStatut());
        assertEquals(StatutPaiement.REMBOURSE, f.s.paiements.paiementsDe(c.utilisateur(), commande.getId()).get(0).statut());
        assertEquals(StatutPaiement.REMBOURSE, f.passerelle.consulter(p.idTransaction()).statut());
        assertEquals(10, f.stockPhysique(offre.getId()));
    }

    @Test
    void rg11_l_annulation_est_refusee_des_qu_une_sous_commande_est_expediee() {
        var v = f.vendeur();
        var c = f.client();
        Offre offre = f.nouvelleOffre(v, 10, "1000");
        Commande commande = f.commander(c, offre);
        f.s.paiements.payer(c.utilisateur(), commande.getId(), f.carteValide());
        long sousCommande = f.s.commandes.detail(c.utilisateur(), commande.getId()).getSousCommandes().get(0).getId();
        f.s.expeditions.commencerPreparation(v.utilisateur(), sousCommande);
        f.s.expeditions.expedier(v.utilisateur(), sousCommande, "DHL", "SUIVI-" + System.nanoTime());

        assertThrows(ValidationException.class, () -> f.s.commandes.annuler(c.utilisateur(), commande.getId()));
    }

    @Test
    void rg15_un_client_ne_peut_pas_payer_la_commande_d_un_autre() {
        var v = f.vendeur();
        var proprietaire = f.client();
        var intrus = f.client();
        Offre offre = f.nouvelleOffre(v, 10, "1000");
        Commande commande = f.commander(proprietaire, offre);

        assertThrows(AccesRefuseException.class,
                () -> f.s.paiements.payer(intrus.utilisateur(), commande.getId(), f.carteValide()));
    }

    @Test
    void les_roles_sont_verifies_dans_la_couche_service() {
        assertThrows(AccesRefuseException.class, () -> f.s.paiements.payer(f.admin, 1, f.carteValide()));
        assertThrows(AccesRefuseException.class, () -> f.s.paiements.payer(null, 1, f.carteValide()));
    }
}
