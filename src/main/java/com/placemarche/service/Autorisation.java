package com.placemarche.service;

import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.AuthentificationException;
import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;

public final class Autorisation {

    private Autorisation() {
    }

    // RG-15 : on vérifie le rôle dans la couche service, jamais dans l'écran
    public static void exigerRole(Utilisateur acteur, Role... rolesAutorises) {
        if (acteur == null) {
            throw new AuthentificationException("Vous devez être connecté pour effectuer cette action.");
        }
        for (Role role : rolesAutorises) {
            if (acteur.getRole() == role) {
                return;
            }
        }
        throw new AccesRefuseException("Accès refusé : cette action n'est pas autorisée pour votre profil.");
    }
}
