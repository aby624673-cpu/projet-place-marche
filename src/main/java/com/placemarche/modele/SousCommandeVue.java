package com.placemarche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SousCommandeVue(long id, long commandeId, String numeroCommande, LocalDateTime dateCommande,
                              long clientId, String clientNom, long boutiqueId, String boutiqueNom,
                              StatutSousCommande statut, BigDecimal sousTotal, BigDecimal totalCommission,
                              BigDecimal montantNet) {
}
