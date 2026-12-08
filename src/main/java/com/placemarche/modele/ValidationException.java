package com.placemarche.modele;

public class ValidationException extends RuntimeException {

    private final String champ;   // null si l'erreur ne concerne pas un champ précis

    public ValidationException(String message) {
        this(null, message);
    }

    public ValidationException(String champ, String message) {
        super(message);
        this.champ = champ;
    }

    public String getChamp() { return champ; }
}
