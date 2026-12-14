package com.placemarche.ui.impression;

import java.util.ArrayList;
import java.util.List;

/** Modèle d'un document commercial imprimable : en-tête, numéro, date, blocs, tableau de lignes, totaux (EF-33). */
public class DocumentCommercial {

    public record Bloc(String titre, List<String> lignes) {
    }

    public final String type;                 // FACTURE, BON DE PRÉPARATION...
    public final String numero;
    public final String date;
    public final List<Bloc> blocs = new ArrayList<>();
    public final List<String> colonnes = new ArrayList<>();
    public final List<Double> largeurs = new ArrayList<>();      // parts relatives
    public final List<Boolean> alignementDroite = new ArrayList<>();
    public final List<String[]> lignes = new ArrayList<>();
    public final List<String[]> totaux = new ArrayList<>();      // {libellé, valeur}
    public final List<String> notes = new ArrayList<>();
    public String nomFichierSuggere;

    public DocumentCommercial(String type, String numero, String date) {
        this.type = type;
        this.numero = numero;
        this.date = date;
        this.nomFichierSuggere = type + "-" + numero;
    }

    public DocumentCommercial colonne(String titre, double largeur, boolean droite) {
        colonnes.add(titre);
        largeurs.add(largeur);
        alignementDroite.add(droite);
        return this;
    }

    public DocumentCommercial bloc(String titre, String... lignes) {
        blocs.add(new Bloc(titre, List.of(lignes)));
        return this;
    }

    public DocumentCommercial ligne(String... cellules) {
        lignes.add(cellules);
        return this;
    }

    public DocumentCommercial total(String libelle, String valeur) {
        totaux.add(new String[]{libelle, valeur});
        return this;
    }

    public DocumentCommercial note(String texte) {
        notes.add(texte);
        return this;
    }
}
