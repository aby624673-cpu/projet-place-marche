package com.placemarche.modele;

import java.math.BigDecimal;

/** Ligne de commande avec les libellés nécessaires à l'affichage et à l'impression. */
public record LigneVue(long ligneId, long sousCommandeId, long boutiqueId, String boutiqueNom, long offreId,
                       long produitId, String produitNom, EtatOffre etat, int quantite, BigDecimal prixUnitaire,
                       BigDecimal tauxCommission, BigDecimal commission, BigDecimal montantNet) {

    public BigDecimal sousTotal() {
        return prixUnitaire.multiply(BigDecimal.valueOf(quantite));
    }
}
