package com.placemarche.modele;

import java.util.List;

/** Données du bon de préparation et de l'étiquette d'expédition d'une sous-commande (EF-32). */
public record DocSousCommande(SousCommandeVue sousCommande, Utilisateur client, Adresse adresse,
                              List<LigneVue> lignes, Expedition expedition) {
}
