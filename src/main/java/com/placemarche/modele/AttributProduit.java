package com.placemarche.modele;

public class AttributProduit {

    private long id;
    private long produitId;
    private String nom;     // ex : couleur
    private String valeur;  // ex : rouge

    public AttributProduit() {
    }

    public AttributProduit(long produitId, String nom, String valeur) {
        this.produitId = produitId;
        this.nom = nom;
        this.valeur = valeur;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getProduitId() { return produitId; }
    public void setProduitId(long produitId) { this.produitId = produitId; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getValeur() { return valeur; }
    public void setValeur(String valeur) { this.valeur = valeur; }
}