package com.placemarche.util;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

public final class MotDePasseUtil {

    private static final int ITERATIONS = 65_536;
    private static final int LONGUEUR_CLE_BITS = 256;
    private static final int LONGUEUR_SEL_OCTETS = 16;
    private static final SecureRandom ALEATOIRE = new SecureRandom();

    private MotDePasseUtil() {
    }

    // Un nouveau sel aléatoire à chaque inscription
    public static String genererSel() {
        byte[] sel = new byte[LONGUEUR_SEL_OCTETS];
        ALEATOIRE.nextBytes(sel);
        return Base64.getEncoder().encodeToString(sel);
    }

    // PBKDF2 : mot de passe + sel -> hash (RG-15)
    public static String hacher(String motDePasse, String sel) {
        PBEKeySpec spec = new PBEKeySpec(motDePasse.toCharArray(),
                Base64.getDecoder().decode(sel), ITERATIONS, LONGUEUR_CLE_BITS);
        try {
            SecretKeyFactory fabrique = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return Base64.getEncoder().encodeToString(fabrique.generateSecret(spec).getEncoded());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Hachage du mot de passe impossible", e);
        } finally {
            spec.clearPassword();
        }
    }

    // Recalcule le hash et le compare (comparaison à temps constant)
    public static boolean verifier(String motDePasse, String sel, String hashAttendu) {
        if (motDePasse == null || sel == null || hashAttendu == null) {
            return false;
        }
        String calcule = hacher(motDePasse, sel);
        return MessageDigest.isEqual(
                calcule.getBytes(StandardCharsets.UTF_8),
                hashAttendu.getBytes(StandardCharsets.UTF_8));
    }
}