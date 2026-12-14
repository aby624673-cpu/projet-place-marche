package com.placemarche.service;

import com.placemarche.modele.StatutSuivi;

import java.util.Optional;

/** Transporteur externe (EF-26) : fournit les événements de suivi d'un colis. */
public interface Transporteur {

    record EvenementTransport(StatutSuivi statut, String description) {
    }

    /** Prochain événement du colis après le dernier connu, ou vide si le colis est livré. */
    Optional<EvenementTransport> prochainEvenement(String numeroSuivi, StatutSuivi dernierStatut);
}
