package com.placemarche.modele;

import java.util.List;

public record FicheProduit(Produit produit, String categorieNom, List<AttributProduit> attributs,
                           List<OffreVue> offres, double noteMoyenne, int nbAvis) {
}
