package com.placemarche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Boutique {

    private long id;
    private long proprietaireId;
    private String nom;
    private String description;
    private String coordonneesReversement;
    private StatutBoutique statut = StatutBoutique.EN_ATTENTE;
    private BigDecimal tauxCommission;   // null = pas de taux propre (RG-08)
    private LocalDateTime dateCreation;

    public Boutique() {
    }

    public Boutique(long proprietaireId, String nom, String description,
                    String coordonneesReversement) {
        this.proprietaireId = proprietaireId;
        this.nom = nom;
        this.description = description;
        this.coordonneesReversement = coordonneesReversement;
    }

    public void valider() { 
        this.statut = StatutBoutique.VALIDEE; 
    }
    public void suspendre() { 
        this.statut = StatutBoutique.SUSPENDUE; 
    }
    public void reactiver() { 
        this.statut = StatutBoutique.VALIDEE; 
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getProprietaireId() { return proprietaireId; }
    public void setProprietaireId(long proprietaireId) { this.proprietaireId = proprietaireId; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getCoordonneesReversement() { return coordonneesReversement; }
    public void setCoordonneesReversement(String c) { this.coordonneesReversement = c; }

    public StatutBoutique getStatut() { return statut; }
    public void setStatut(StatutBoutique statut) { this.statut = statut; }

    public BigDecimal getTauxCommission() { return tauxCommission; }
    public void setTauxCommission(BigDecimal tauxCommission) { this.tauxCommission = tauxCommission; }

    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }
}