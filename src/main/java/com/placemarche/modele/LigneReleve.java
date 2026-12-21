package com.placemarche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record LigneReleve(String numeroCommande, LocalDateTime date, String produit, int quantite,
                          BigDecimal brut, BigDecimal commission, BigDecimal net) {
}
