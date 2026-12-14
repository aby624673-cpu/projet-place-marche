package com.placemarche.modele;

import java.time.LocalDateTime;

public record EvenementSuivi(long id, long expeditionId, StatutSuivi statut, String description,
                             LocalDateTime dateEvenement) {
}
