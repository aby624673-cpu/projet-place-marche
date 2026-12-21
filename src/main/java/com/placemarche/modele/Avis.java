package com.placemarche.modele;

import java.time.LocalDateTime;

public record Avis(long id, long ligneCommandeId, long utilisateurId, String auteur, long offreId,
                   int note, String commentaire, LocalDateTime dateAvis) {
}
