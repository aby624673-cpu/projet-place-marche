package com.placemarche.service;

import com.placemarche.dao.UtilisateurDao;
import com.placemarche.modele.AuthentificationException;
import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;
import com.placemarche.util.MotDePasseUtil;

import java.util.Optional;

public class UtilisateurService {

    private static final String FORMAT_EMAIL = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";
    private static final int LONGUEUR_MIN_MOT_DE_PASSE = 8;

    private final UtilisateurDao utilisateurDao;

    public UtilisateurService(UtilisateurDao utilisateurDao) {
        this.utilisateurDao = utilisateurDao;
    }

    // EF-01 : inscription d'un client
    public Utilisateur inscrire(String nom, String email, String motDePasse, String telephone) {
        String nomValide = Validation.texteObligatoire(nom, "nom", 100);
        if (email == null || !email.trim().matches(FORMAT_EMAIL) || email.trim().length() > 150) {
            throw new ValidationException("e-mail", "L'adresse e-mail n'est pas valide.");
        }
        if (motDePasse == null || motDePasse.length() < LONGUEUR_MIN_MOT_DE_PASSE) {
            throw new ValidationException("mot de passe", "Le mot de passe doit contenir au moins "
                    + LONGUEUR_MIN_MOT_DE_PASSE + " caractères.");
        }
        String telephoneValide = Validation.telephoneFacultatif(telephone, "téléphone");
        String emailNormalise = email.trim().toLowerCase();

        return Transactions.executer(conn -> {
            if (utilisateurDao.existeParEmail(conn, emailNormalise)) {
                throw new ValidationException("e-mail", "Cette adresse e-mail est déjà utilisée.");
            }
            String sel = MotDePasseUtil.genererSel();
            String hash = MotDePasseUtil.hacher(motDePasse, sel);
            Utilisateur nouveau = new Utilisateur(nomValide, emailNormalise, hash, sel,
                    telephoneValide, Role.CLIENT);
            return utilisateurDao.creer(conn, nouveau);
        });
    }

    // Connexion par e-mail et mot de passe
    public Utilisateur connecter(String email, String motDePasse) {
        if (email == null || email.isBlank() || motDePasse == null || motDePasse.isEmpty()) {
            throw new ValidationException("L'e-mail et le mot de passe sont obligatoires.");
        }
        return Transactions.executer(conn -> {
            Optional<Utilisateur> trouve = utilisateurDao.trouverParEmail(conn, email.trim().toLowerCase());
            // Même message si l'e-mail est inconnu ou si le mot de passe est faux
            if (trouve.isEmpty() || !trouve.get().verifierMotDePasse(motDePasse)) {
                throw new AuthentificationException("E-mail ou mot de passe incorrect.");
            }
            return trouve.get();
        });
    }
}
