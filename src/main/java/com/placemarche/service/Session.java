package com.placemarche.service;

import com.placemarche.modele.Utilisateur;

// Utilisateur connecté, conservé pour l'interface graphique
public final class Session {

    private static Utilisateur courant;

    private Session() {
    }

    public static synchronized void ouvrir(Utilisateur utilisateur) { courant = utilisateur; }

    public static synchronized void fermer() { courant = null; }

    public static synchronized Utilisateur utilisateur() { return courant; }

    public static synchronized boolean estConnecte() { return courant != null; }
}
