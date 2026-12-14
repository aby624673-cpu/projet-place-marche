package com.placemarche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProduitResume(long produitId, String nom, String marque, long categorieId, BigDecimal prixMin,
                            int nbOffres, double noteMoyenne, LocalDateTime dateCreation) {
}
