package com.placemarche.modele;

import java.math.BigDecimal;

public class Categorie {

    private long id;
    private Long parentId;              // null pour une catégorie racine
    private String nom;
    private BigDecimal tauxCommission;  // null = pas de taux propre (RG-08)
    //constructeur vide ,elle sera generer par le DAO
    public Categorie() {
    }

    public Categorie(Long parentId, String nom, BigDecimal tauxCommission) {
        this.parentId = parentId;
        this.nom = nom;
        this.tauxCommission = tauxCommission;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public BigDecimal getTauxCommission() { return tauxCommission; }
    public void setTauxCommission(BigDecimal tauxCommission) { this.tauxCommission = tauxCommission; }
}
