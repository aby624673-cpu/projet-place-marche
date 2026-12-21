package com.placemarche.modele;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** EF-23 : chiffre d'affaires brut, commissions et montant net à reverser sur une période. */
public record ReleveVendeur(long boutiqueId, String boutiqueNom, String coordonneesReversement, LocalDate du,
                            LocalDate au, BigDecimal brut, BigDecimal commissions, BigDecimal net,
                            List<LigneReleve> lignes) {
}
