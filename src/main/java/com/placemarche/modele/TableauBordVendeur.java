package com.placemarche.modele;

import java.math.BigDecimal;
import java.util.List;

public record TableauBordVendeur(long sousCommandesATraiter, List<Offre> offresSousSeuil, BigDecimal caDuMois,
                                 AlerteExpiration expiration) {
}
