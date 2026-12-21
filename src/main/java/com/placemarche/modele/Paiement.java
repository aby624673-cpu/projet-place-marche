package com.placemarche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record Paiement(long id, long commandeId, String idTransaction, BigDecimal montant,
                       StatutPaiement statut, LocalDateTime datePaiement, LocalDateTime dateRemboursement) {
}
