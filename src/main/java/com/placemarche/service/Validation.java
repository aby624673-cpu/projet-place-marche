package com.placemarche.service;

import com.placemarche.modele.ValidationException;

public final class Validation {

    private Validation() {
    }

    public static String texteObligatoire(String valeur, String champ, int max) {
        if (valeur == null || valeur.isBlank()) {
            throw new ValidationException(champ, "Le champ « " + champ + " » est obligatoire.");
        }
        String net = valeur.trim();
        if (net.length() > max) {
            throw new ValidationException(champ, "Le champ « " + champ
                    + " » ne doit pas dépasser " + max + " caractères.");
        }
        return net;
    }

    // Renvoie null si le champ est vide
    public static String texteFacultatif(String valeur, String champ, int max) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        String net = valeur.trim();
        if (net.length() > max) {
            throw new ValidationException(champ, "Le champ « " + champ
                    + " » ne doit pas dépasser " + max + " caractères.");
        }
        return net;
    }

    public static String telephoneFacultatif(String valeur, String champ) {
        String net = texteFacultatif(valeur, champ, 30);
        if (net != null && !net.matches("^[0-9+ ]{6,30}$")) {
            throw new ValidationException(champ, "Le champ « " + champ
                    + " » n'est pas un numéro valide (chiffres, espaces et + uniquement).");
        }
        return net;
    }
        public static final int TAILLE_PAGE_MAX = 50;

    public static int taillePage(int taille) {
        if (taille < 1 || taille > TAILLE_PAGE_MAX) {
            throw new ValidationException("taille",
                    "La taille de page doit être comprise entre 1 et " + TAILLE_PAGE_MAX + ".");
        }
        return taille;
    }

    // Numéro de page (à partir de 1) -> décalage SQL (OFFSET)
    public static int decalage(int page, int taille) {
        if (page < 1) {
            throw new ValidationException("page", "Le numéro de page doit être au moins 1.");
        }
        return (page - 1) * taillePage(taille);
    }
}
