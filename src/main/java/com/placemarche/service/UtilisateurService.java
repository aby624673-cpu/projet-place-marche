package com.placemarche.service;

import com.placemarche.dao.UtilisateurDao;
import com.placemarche.modele.AuthentificationException;
import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;
import com.placemarche.util.LimiteurTentatives;
import com.placemarche.util.MotDePasseUtil;

import java.util.Optional;

public class UtilisateurService {

    private static final String FORMAT_EMAIL = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";
    private static final int LONGUEUR_MIN_MOT_DE_PASSE = 8;
    private static final int LONGUEUR_MAX_MOT_DE_PASSE = 128;

    // 5 échecs en 15 minutes bloquent la connexion à ce compte pendant 15 minutes
    private static final LimiteurTentatives LIMITEUR =
            new LimiteurTentatives(5, 15 * 60_000L, 15 * 60_000L);

    private static final String FAUX_SEL = MotDePasseUtil.genererSel();
    private static final String FAUX_HASH = MotDePasseUtil.hacher("mot-de-passe-factice-0", FAUX_SEL);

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
        if (motDePasse.length() > LONGUEUR_MAX_MOT_DE_PASSE) {      // évite de gaspiller du calcul PBKDF2
            throw new ValidationException("mot de passe", "Le mot de passe ne doit pas dépasser "
                    + LONGUEUR_MAX_MOT_DE_PASSE + " caractères.");
        }
        if (!motDePasse.matches(".*\\p{L}.*") || !motDePasse.matches(".*\\d.*")) {
            throw new ValidationException("mot de passe", "Le mot de passe doit contenir au moins une lettre et un chiffre.");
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
        String cle = email.trim().toLowerCase();
        long attente = LIMITEUR.secondesRestantes(cle);
        if (attente > 0) {
            throw new AuthentificationException("Trop de tentatives échouées. Réessayez dans "
                    + ((attente + 59) / 60) + " minute(s).");
        }
        if (motDePasse.length() > LONGUEUR_MAX_MOT_DE_PASSE) {
            LIMITEUR.enregistrerEchec(cle);
            throw new AuthentificationException("E-mail ou mot de passe incorrect.");
        }
        Optional<Utilisateur> trouve = Transactions.executer(conn -> utilisateurDao.trouverParEmail(conn, cle));
        // Le hachage est calculé même si l'e-mail est inconnu : le temps de réponse ne révèle pas l'existence du compte
        boolean valide = trouve.isPresent()
                ? trouve.get().verifierMotDePasse(motDePasse)
                : MotDePasseUtil.verifier(motDePasse, FAUX_SEL, FAUX_HASH);
        // Même message si l'e-mail est inconnu ou si le mot de passe est faux
        if (!valide) {
            LIMITEUR.enregistrerEchec(cle);
            throw new AuthentificationException("E-mail ou mot de passe incorrect.");
        }
        LIMITEUR.reinitialiser(cle);
        return trouve.get();
    }

    // Relit l'utilisateur en base (son rôle a pu changer : boutique validée par l'administrateur)
    public Utilisateur recharger(long id) {
        return Transactions.executer(conn -> utilisateurDao.trouverParId(conn, id)
                .orElseThrow(() -> new AuthentificationException("Compte introuvable.")));
    }
}
