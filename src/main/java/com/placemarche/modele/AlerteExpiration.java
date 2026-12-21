package com.placemarche.modele;

import java.util.List;

/** Produits d'un vendeur ayant atteint (ou presque) leur date d'expiration, encore en vente. */
public record AlerteExpiration(List<OffreProduit> expirees, List<OffreProduit> bientotExpirees) {

    public boolean estVide() {
        return expirees.isEmpty() && bientotExpirees.isEmpty();
    }
}
