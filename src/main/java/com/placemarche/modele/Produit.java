package com.placemarche.modele;

import java.time.LocalDateTime;

public class Produit {

    private long id;
    private long categorieId;
    private String nom;
    private String description;
    private String marque;
    private LocalDateTime dateCreation;

    public Produit() {
    }

    public Produit(long categorieId, String nom, String description, String marque) {
        this.categorieId = categorieId;
        this.nom = nom;
        this.description = description;
        this.marque = marque;
    }

    public long getId() { 
        return id; 
    }
    public void setId(long id) { 
        this.id = id; 
    }

    public long getCategorieId() { 
        return categorieId; 
    }
    public void setCategorieId(long categorieId) { 
        this.categorieId = categorieId; 
    }

    public String getNom() { 
        return nom; 
    }
    public void setNom(String nom) { 
        this.nom = nom; 
    }

    public String getDescription() { 
        return description; 
    }
    public void setDescription(String description) { 
        this.description = description; 
    }

    public String getMarque() { return marque; 

    }
    public void setMarque(String marque) { 
        this.marque = marque; 
    }

    public LocalDateTime getDateCreation() { 
        return dateCreation; 
    }
    public void setDateCreation(LocalDateTime dateCreation) { 
        this.dateCreation = dateCreation; 
    }
}
