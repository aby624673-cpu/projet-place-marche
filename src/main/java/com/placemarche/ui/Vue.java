package com.placemarche.ui;

import com.placemarche.modele.Utilisateur;
import com.placemarche.service.Services;
import com.placemarche.service.Session;

import javax.swing.JPanel;
import java.awt.BorderLayout;

/** Écran de l'application : une vue et son contrôleur (aucune règle métier ni SQL ici). */
public abstract class Vue extends JPanel {

    protected final FenetrePrincipale fenetre;

    protected Vue(FenetrePrincipale fenetre) {
        super(new BorderLayout(10, 10));
        this.fenetre = fenetre;
        setBorder(Theme.marge(16));
        setBackground(Theme.FOND);
    }

    protected Services services() {
        return Application.services();
    }

    protected Utilisateur moi() {
        return Session.utilisateur();
    }

    /** Recharge les données de l'écran (appelé à chaque affichage). */
    public abstract void actualiser();
}
