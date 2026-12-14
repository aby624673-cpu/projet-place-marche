package com.placemarche.modele;

import java.math.BigDecimal;

public record TableauBordAdmin(long boutiquesAValider, BigDecimal commissionsPercues, BigDecimal commissionsDuMois) {
}
