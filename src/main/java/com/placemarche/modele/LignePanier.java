package com.placemarche.modele;

public class LignePanier {

    private long id;
    private long panierId;
    private long offreId;
    private Offre offre;     // chargée par le DAO pour calculer le total
    private int quantite;

    public LignePanier() {
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getPanierId() { return panierId; }
    public void setPanierId(long panierId) { this.panierId = panierId; }

    public long getOffreId() { return offreId; }
    public void setOffreId(long offreId) { this.offreId = offreId; }

    public Offre getOffre() { return offre; }
    public void setOffre(Offre offre) {
        this.offre = offre;
        this.offreId = offre.getId();
    }

    public int getQuantite() { return quantite; }
    public void setQuantite(int quantite) { this.quantite = quantite; }
}
