package com.placemarche.modele;

import java.math.BigDecimal;
<<<<<<< HEAD

/** Une offre telle que la voit le client sur la fiche produit. */
public record OffreVue(long offreId, long boutiqueId, String boutiqueNom, EtatOffre etat, BigDecimal prix,
                       int stockDisponible, double noteMoyenne, int nbAvis) {
=======
import java.time.LocalDate;

/** Une offre telle que la voit le client sur la fiche produit. */
public record OffreVue(long offreId, long boutiqueId, String boutiqueNom, EtatOffre etat, BigDecimal prix,
                       int stockDisponible, double noteMoyenne, int nbAvis, LocalDate dateExpiration) {
>>>>>>> j2-modele
}
