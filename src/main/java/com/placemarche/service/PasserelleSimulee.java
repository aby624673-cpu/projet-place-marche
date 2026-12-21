package com.placemarche.service;

import com.placemarche.modele.StatutPaiement;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simulateur de passerelle de paiement (mode test).
 * Carte de test acceptée : 4242 4242 4242 4242. Carte refusée (fonds insuffisants) : 4000 0000 0000 0002.
 * Toute autre carte doit être valide (clé de Luhn, CVV de 3 ou 4 chiffres ; la date d'expiration est facultative).
 */
public class PasserelleSimulee implements PasserellePaiement {

    public static final String CARTE_ACCEPTEE = "4242424242424242";
    public static final String CARTE_REFUSEE = "4000000000000002";

    private final ConcurrentHashMap<String, Transaction> transactions = new ConcurrentHashMap<>();

    @Override
    public Transaction debiter(String idTransaction, BigDecimal montant, Carte carte) {
        // computeIfAbsent est atomique : un même identifiant ne débite jamais deux fois
        return transactions.computeIfAbsent(idTransaction, id -> decider(id, montant, carte));
    }

    @Override
    public Transaction consulter(String idTransaction) {
        Transaction t = transactions.get(idTransaction);
        return t != null ? t
                : new Transaction(idTransaction, BigDecimal.ZERO, StatutPaiement.ECHOUE, "Transaction inconnue.");
    }

    @Override
    public Transaction rembourser(String idTransaction) {
        return transactions.compute(idTransaction, (id, actuelle) -> {
            if (actuelle == null) {
                return new Transaction(id, BigDecimal.ZERO, StatutPaiement.ECHOUE, "Transaction inconnue.");
            }
            if (actuelle.statut() == StatutPaiement.REUSSI) {
                return new Transaction(id, actuelle.montant(), StatutPaiement.REMBOURSE, "Remboursement effectué.");
            }
            return actuelle;     // déjà remboursée (idempotent) ou jamais encaissée
        });
    }

    private Transaction decider(String id, BigDecimal montant, Carte carte) {
        if (carte == null || montant == null || montant.signum() <= 0) {
            return refus(id, montant, "Données de paiement invalides.");
        }
        String numero = carte.numero() == null ? "" : carte.numero().replaceAll("[ -]", "");
        if (!numero.matches("\\d{13,19}") || !luhn(numero)) {
            return refus(id, montant, "Numéro de carte invalide.");
        }
        // La date d'expiration est facultative dans le simulateur ; si elle est fournie, elle est contrôlée
        if (carte.expirationFournie() && (carte.moisExpiration() < 1 || carte.moisExpiration() > 12
                || carte.anneeExpiration() < 2000
                || YearMonth.of(carte.anneeExpiration(), carte.moisExpiration()).isBefore(YearMonth.now()))) {
            return refus(id, montant, "Carte expirée ou date d'expiration invalide.");
        }
        if (carte.cvv() == null || !carte.cvv().matches("\\d{3,4}")) {
            return refus(id, montant, "Code de sécurité (CVV) invalide.");
        }
        if (CARTE_REFUSEE.equals(numero)) {
            return refus(id, montant, "Paiement refusé par la banque (fonds insuffisants).");
        }
        return new Transaction(id, montant, StatutPaiement.REUSSI, "Paiement accepté.");
    }

    private Transaction refus(String id, BigDecimal montant, String message) {
        return new Transaction(id, montant == null ? BigDecimal.ZERO : montant, StatutPaiement.ECHOUE, message);
    }

    static boolean luhn(String numero) {
        int somme = 0;
        boolean doubler = false;
        for (int i = numero.length() - 1; i >= 0; i--) {
            int chiffre = numero.charAt(i) - '0';
            if (doubler) {
                chiffre *= 2;
                if (chiffre > 9) {
                    chiffre -= 9;
                }
            }
            somme += chiffre;
            doubler = !doubler;
        }
        return somme % 10 == 0;
    }
}
