package com.placemarche.modele;

import java.time.LocalDateTime;

public record Expedition(long id, long sousCommandeId, String transporteur, String numeroSuivi,
                         LocalDateTime dateExpedition) {
}
