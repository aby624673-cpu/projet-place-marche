package com.placemarche.modele;

/** Ce qu'il faut savoir d'une ligne de commande pour décider si un avis est permis (RG-14). */
public record ContexteAvis(long ligneId, long clientId, long offreId, StatutSousCommande statutSousCommande) {
}
