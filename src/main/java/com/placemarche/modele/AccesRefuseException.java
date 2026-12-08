package com.placemarche.modele;

// L'utilisateur est connecté, mais son rôle ne lui permet pas cette action (RG-15)
public class AccesRefuseException extends RuntimeException {
    public AccesRefuseException(String message) {
        super(message);
    }
}
