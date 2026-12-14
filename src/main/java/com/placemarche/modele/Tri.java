package com.placemarche.modele;

public enum Tri {
    PERTINENCE("Pertinence"),
    PRIX_CROISSANT("Prix croissant"),
    PRIX_DECROISSANT("Prix décroissant"),
    NOUVEAUTE("Nouveauté");

    private final String libelle;

    Tri(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String toString() {
        return libelle;
    }
}
