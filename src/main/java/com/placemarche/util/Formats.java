package com.placemarche.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Formats d'affichage : montants en FCFA (12 500 FCFA) et dates jj/mm/aaaa. */
public final class Formats {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private Formats() {
    }

    public static String montant(BigDecimal valeur) {
        if (valeur == null) {
            return "";
        }
        DecimalFormatSymbols symboles = new DecimalFormatSymbols(Locale.FRANCE);
        symboles.setGroupingSeparator(' ');
        symboles.setDecimalSeparator(',');
        BigDecimal arrondi = valeur.setScale(2, RoundingMode.HALF_UP);
        boolean entier = arrondi.stripTrailingZeros().scale() <= 0;
        DecimalFormat format = new DecimalFormat(entier ? "#,##0" : "#,##0.00", symboles);
        return format.format(arrondi) + " FCFA";
    }

    public static String pourcentage(BigDecimal taux) {
        if (taux == null) {
            return "";
        }
        return taux.multiply(BigDecimal.valueOf(100)).stripTrailingZeros().toPlainString() + " %";
    }

    public static String date(LocalDate date) {
        return date == null ? "" : date.format(DATE);
    }

    public static String date(LocalDateTime date) {
        return date == null ? "" : date.format(DATE);
    }

    public static String dateHeure(LocalDateTime date) {
        return date == null ? "" : date.format(DATE_HEURE);
    }

    /** Lit un montant saisi par l'utilisateur (« 12 500 », « 12500,50 »). Lève NumberFormatException. */
    public static BigDecimal lireMontant(String texte) {
        if (texte == null) {
            throw new NumberFormatException("vide");
        }
        String net = texte.replace("FCFA", "").replace('\u00A0', ' ').replace(" ", "").replace(',', '.').trim();
        return new BigDecimal(net);
    }

    /** Lit une date saisie au format jj/mm/aaaa. Lève DateTimeParseException. */
    public static LocalDate lireDate(String texte) {
        return LocalDate.parse(texte.trim(), DATE);
    }
}
