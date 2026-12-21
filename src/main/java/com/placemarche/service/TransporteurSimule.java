package com.placemarche.service;

import com.placemarche.modele.StatutSuivi;

import java.util.Optional;
import java.util.Random;

/** Simule un transporteur : PREPAREE -> EXPEDIEE -> EN_TRANSIT -> LIVREE, avec un échec de livraison possible. */
public class TransporteurSimule implements Transporteur {

    private final double probabiliteEchec;
    private final Random hasard;

    public TransporteurSimule() {
        this(0.0, new Random());
    }

    public TransporteurSimule(double probabiliteEchec, Random hasard) {
        this.probabiliteEchec = probabiliteEchec;
        this.hasard = hasard;
    }

    @Override
    public synchronized Optional<EvenementTransport> prochainEvenement(String numeroSuivi, StatutSuivi dernier) {
        return switch (dernier) {
            case PREPAREE -> Optional.of(new EvenementTransport(StatutSuivi.EXPEDIEE, "Colis pris en charge"));
            case EXPEDIEE -> Optional.of(new EvenementTransport(StatutSuivi.EN_TRANSIT, "Colis en transit"));
            case EN_TRANSIT -> hasard.nextDouble() < probabiliteEchec
                    ? Optional.of(new EvenementTransport(StatutSuivi.ECHEC, "Échec de livraison : destinataire absent"))
                    : Optional.of(new EvenementTransport(StatutSuivi.LIVREE, "Colis livré"));
            case ECHEC -> Optional.of(new EvenementTransport(StatutSuivi.EN_TRANSIT, "Nouvelle tentative de livraison"));
            case LIVREE -> Optional.empty();
        };
    }
}
