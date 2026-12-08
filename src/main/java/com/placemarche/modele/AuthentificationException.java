package com.placemarche.modele;

// E-mail inconnu ou mot de passe incorrect
public class AuthentificationException extends RuntimeException {
    public AuthentificationException(String message) {
        super(message);
    }
}