package com.placemarche.service;

import com.placemarche.dao.ReinitialisationDao;
import com.placemarche.dao.ReinitialisationDaoJdbc;
import com.placemarche.dao.UtilisateurDao;
import com.placemarche.modele.DemandeReinitialisation;
import com.placemarche.modele.AuthentificationException;
import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;
import com.placemarche.util.DatabaseUtil;
import com.placemarche.util.Journal;
import com.placemarche.util.LimiteurTentatives;
import com.placemarche.util.MotDePasseUtil;

import java.security.SecureRandom;
import java.time.LocalDateTime;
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

    // Au plus 3 demandes de code par adresse et par 15 minutes ; 5 essais de code par demande
    private static final LimiteurTentatives LIMITEUR_DEMANDES =
            new LimiteurTentatives(3, 15 * 60_000L, 15 * 60_000L);
    private static final int ESSAIS_CODE_MAX = 5;
    private static final int VALIDITE_CODE_MINUTES = 15;
    private static final SecureRandom ALEA = new SecureRandom();

    private final UtilisateurDao utilisateurDao;
    private final ReinitialisationDao reinitialisationDao;

    public UtilisateurService(UtilisateurDao utilisateurDao) {
        this(utilisateurDao, new ReinitialisationDaoJdbc());
    }

    public UtilisateurService(UtilisateurDao utilisateurDao, ReinitialisationDao reinitialisationDao) {
        this.utilisateurDao = utilisateurDao;
        this.reinitialisationDao = reinitialisationDao;
    }

    // ==================== mot de passe oublié ====================

    /**
     * Étape 1 : génère un code à 6 chiffres valable 15 minutes (haché en base) et « l'envoie » par e-mail
     * (simulé : trace dans le journal). Renvoie le code seulement en mode démonstration
     * (reinitialisation.mode.demo=true dans config.properties) ; sinon null. La réponse est la même que
     * l'adresse existe ou non : on ne révèle pas quels comptes existent.
     */
    public String demanderReinitialisation(String email) {
        String adresse = normaliserEmail(email);
        long attente = LIMITEUR_DEMANDES.secondesRestantes(adresse);
        if (attente > 0) {
            throw new AuthentificationException("Trop de demandes. Réessayez dans " + ((attente + 59) / 60)
                    + " minute(s).");
        }
        LIMITEUR_DEMANDES.enregistrerEchec(adresse);                // chaque demande compte
        String code = String.format("%06d", ALEA.nextInt(1_000_000));
        boolean cree = Transactions.executer(conn -> {
            Optional<Utilisateur> trouve = utilisateurDao.trouverParEmail(conn, adresse);
            if (trouve.isEmpty()) {
                return false;
            }
            reinitialisationDao.invaliderAnciennes(conn, trouve.get().getId());
            String sel = MotDePasseUtil.genererSel();
            reinitialisationDao.creer(conn, trouve.get().getId(), MotDePasseUtil.hacher(code, sel), sel,
                    LocalDateTime.now().plusMinutes(VALIDITE_CODE_MINUTES));
            return true;
        });
        if (!cree) {
            MotDePasseUtil.hacher(code, FAUX_SEL);                   // même temps de réponse
            return null;
        }
        Journal.ecrire("E-MAIL (simulé) à " + adresse + " : votre code de réinitialisation est " + code
                + " (valable " + VALIDITE_CODE_MINUTES + " minutes)");
        return DatabaseUtil.proprieteBool("reinitialisation.mode.demo", false) ? code : null;
    }

    /** Étape 2 : le code reçu + le nouveau mot de passe. Le code est à usage unique et limité à 5 essais. */
    public void reinitialiserMotDePasse(String email, String code, String nouveauMotDePasse) {
        String adresse = normaliserEmail(email);
        validerMotDePasse(nouveauMotDePasse, "nouveau mot de passe");
        if (code == null || !code.trim().matches("\\d{6}")) {
            throw new ValidationException("code", "Le code est composé de 6 chiffres.");
        }
        String codeSaisi = code.trim();
        // Le décompte des essais doit survivre à l'échec : on renvoie un état et on lève l'erreur APRÈS le commit
        int etat = Transactions.executer(conn -> {
            Optional<Utilisateur> trouve = utilisateurDao.trouverParEmail(conn, adresse);
            if (trouve.isEmpty()) {
                MotDePasseUtil.verifier(codeSaisi, FAUX_SEL, FAUX_HASH);
                return 1;
            }
            Optional<DemandeReinitialisation> demande = reinitialisationDao.derniereActive(conn, trouve.get().getId());
            if (demande.isEmpty() || demande.get().expireLe().isBefore(LocalDateTime.now())
                    || demande.get().tentatives() >= ESSAIS_CODE_MAX) {
                MotDePasseUtil.verifier(codeSaisi, FAUX_SEL, FAUX_HASH);
                return 1;
            }
            if (!MotDePasseUtil.verifier(codeSaisi, demande.get().sel(), demande.get().codeHash())) {
                reinitialisationDao.incrementerTentatives(conn, demande.get().id());
                return 1;
            }
            reinitialisationDao.marquerUtilisee(conn, demande.get().id());
            String sel = MotDePasseUtil.genererSel();
            utilisateurDao.changerMotDePasse(conn, trouve.get().getId(), MotDePasseUtil.hacher(nouveauMotDePasse, sel), sel);
            return 0;
        });
        if (etat != 0) {
            throw new AuthentificationException("Code incorrect ou expiré. Demandez un nouveau code si besoin.");
        }
        LIMITEUR.reinitialiser(adresse);                            // le compte est de nouveau utilisable
        Journal.ecrire("COMPTE : mot de passe réinitialisé pour " + adresse);
    }

    // ==================== mon compte (utilisateur connecté) ====================

    public Utilisateur changerMotDePasse(Utilisateur acteur, String ancien, String nouveau) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR, Role.ADMIN);
        validerMotDePasse(nouveau, "nouveau mot de passe");
        return Transactions.executer(conn -> {
            Utilisateur courant = utilisateurDao.trouverParId(conn, acteur.getId())
                    .orElseThrow(() -> new AuthentificationException("Compte introuvable."));
            verifierMotDePasseActuel(courant, ancien, "mot de passe actuel");
            if (courant.verifierMotDePasse(nouveau)) {
                throw new ValidationException("nouveau mot de passe",
                        "Le nouveau mot de passe doit être différent de l'actuel.");
            }
            String sel = MotDePasseUtil.genererSel();
            utilisateurDao.changerMotDePasse(conn, courant.getId(), MotDePasseUtil.hacher(nouveau, sel), sel);
            return utilisateurDao.trouverParId(conn, courant.getId()).orElseThrow();
        });
    }

    /** Change l'identifiant de connexion (l'adresse e-mail). Le mot de passe actuel est exigé. */
    public Utilisateur changerEmail(Utilisateur acteur, String motDePasse, String nouvelEmail) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR, Role.ADMIN);
        String adresse = normaliserEmail(nouvelEmail);
        return Transactions.executer(conn -> {
            Utilisateur courant = utilisateurDao.trouverParId(conn, acteur.getId())
                    .orElseThrow(() -> new AuthentificationException("Compte introuvable."));
            verifierMotDePasseActuel(courant, motDePasse, "mot de passe actuel");
            if (adresse.equals(courant.getEmail())) {
                throw new ValidationException("nouvel e-mail", "C'est déjà l'adresse de votre compte.");
            }
            if (utilisateurDao.existeParEmail(conn, adresse)) {
                throw new ValidationException("nouvel e-mail", "Cette adresse e-mail est déjà utilisée.");
            }
            utilisateurDao.changerEmail(conn, courant.getId(), adresse);
            Journal.ecrire("E-MAIL (simulé) à " + courant.getEmail() + " : l'adresse de votre compte est devenue "
                    + adresse);
            return utilisateurDao.trouverParId(conn, courant.getId()).orElseThrow();
        });
    }

    public Utilisateur modifierProfil(Utilisateur acteur, String nom, String telephone) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR, Role.ADMIN);
        String nomValide = Validation.texteObligatoire(nom, "nom", 100);
        String telephoneValide = Validation.telephoneFacultatif(telephone, "téléphone");
        return Transactions.executer(conn -> {
            utilisateurDao.modifierProfil(conn, acteur.getId(), nomValide, telephoneValide);
            return utilisateurDao.trouverParId(conn, acteur.getId()).orElseThrow();
        });
    }

    private void verifierMotDePasseActuel(Utilisateur courant, String saisi, String champ) {
        String cle = courant.getEmail();
        long attente = LIMITEUR.secondesRestantes(cle);
        if (attente > 0) {
            throw new AuthentificationException("Trop de tentatives échouées. Réessayez dans "
                    + ((attente + 59) / 60) + " minute(s).");
        }
        if (saisi == null || saisi.length() > LONGUEUR_MAX_MOT_DE_PASSE || !courant.verifierMotDePasse(saisi)) {
            LIMITEUR.enregistrerEchec(cle);
            throw new ValidationException(champ, "Le mot de passe actuel est incorrect.");
        }
        LIMITEUR.reinitialiser(cle);
    }

    private String normaliserEmail(String email) {
        if (email == null || !email.trim().matches(FORMAT_EMAIL) || email.trim().length() > 150) {
            throw new ValidationException("e-mail", "L'adresse e-mail n'est pas valide.");
        }
        return email.trim().toLowerCase();
    }

    private void validerMotDePasse(String motDePasse, String champ) {
        if (motDePasse == null || motDePasse.length() < LONGUEUR_MIN_MOT_DE_PASSE) {
            throw new ValidationException(champ, "Le mot de passe doit contenir au moins "
                    + LONGUEUR_MIN_MOT_DE_PASSE + " caractères.");
        }
        if (motDePasse.length() > LONGUEUR_MAX_MOT_DE_PASSE) {
            throw new ValidationException(champ, "Le mot de passe ne doit pas dépasser "
                    + LONGUEUR_MAX_MOT_DE_PASSE + " caractères.");
        }
        if (!motDePasse.matches(".*\\p{L}.*") || !motDePasse.matches(".*\\d.*")) {
            throw new ValidationException(champ, "Le mot de passe doit contenir au moins une lettre et un chiffre.");
        }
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
