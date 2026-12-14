package com.placemarche.modele;

import java.util.List;

/** Données de la facture d'une commande (EF-32). */
public record DocFacture(Commande commande, Utilisateur client, Adresse adresse, List<LigneVue> lignes,
                         Paiement paiement) {
}
