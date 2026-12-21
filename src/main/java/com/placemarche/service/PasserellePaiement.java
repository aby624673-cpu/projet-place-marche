package com.placemarche.service;

import com.placemarche.modele.StatutPaiement;

import java.math.BigDecimal;

/**
 * Passerelle de paiement (EF-20, EF-21). Le service métier ne dépend que de cette interface :
 * une implémentation HTTP (Stripe en mode test, PayDunya...) peut remplacer le simulateur sans toucher au reste.
 */
public interface PasserellePaiement {

    /** Données de carte : jamais stockées, jamais journalisées (toString masqué). */
    record Carte(String numero, String titulaire, int moisExpiration, int anneeExpiration, String cvv) {
        /** Carte sans date d'expiration (mode test) : mois et année à 0 = non fournis. */
        public static Carte sansExpiration(String numero, String titulaire, String cvv) {
            return new Carte(numero, titulaire, 0, 0, cvv);
        }

        public boolean expirationFournie() {
            return moisExpiration != 0 || anneeExpiration != 0;
        }

        @Override
        public String toString() {
            return "Carte{****}";
        }
    }

    record Transaction(String idTransaction, BigDecimal montant, StatutPaiement statut, String message) {
    }

    /** Débite la carte. Appeler deux fois avec le même idTransaction ne débite qu'une fois. */
    Transaction debiter(String idTransaction, BigDecimal montant, Carte carte);

    /** EF-21 : consultation du statut d'une transaction auprès de la passerelle. */
    Transaction consulter(String idTransaction);

    /** Remboursement total (idempotent). */
    Transaction rembourser(String idTransaction);
}
