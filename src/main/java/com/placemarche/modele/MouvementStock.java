package com.placemarche.modele;

import java.time.LocalDateTime;

public class MouvementStock {

    private long id;
    private long offreId;
    private Long utilisateurId;      // null = mouvement fait par le système
    private TypeMouvement type;
    private int quantite;
    private String commentaire;
    private LocalDateTime date;

    public MouvementStock() {
    }

    public MouvementStock(long offreId, Long utilisateurId, TypeMouvement type,
                          int quantite, String commentaire) {
        this.offreId = offreId;
        this.utilisateurId = utilisateurId;
        this.type = type;
        this.quantite = quantite;
        this.commentaire = commentaire;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getOffreId() { return offreId; }
    public void setOffreId(long offreId) { this.offreId = offreId; }

    public Long getUtilisateurId() { return utilisateurId; }
    public void setUtilisateurId(Long utilisateurId) { this.utilisateurId = utilisateurId; }

    public TypeMouvement getType() { return type; }
    public void setType(TypeMouvement type) { this.type = type; }

    public int getQuantite() { return quantite; }
    public void setQuantite(int quantite) { this.quantite = quantite; }

    public String getCommentaire() { return commentaire; }
    public void setCommentaire(String commentaire) { this.commentaire = commentaire; }

    public LocalDateTime getDate() { return date; }
    public void setDate(LocalDateTime date) { this.date = date; }
}