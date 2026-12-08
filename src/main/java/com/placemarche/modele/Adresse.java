package com.placemarche.modele;

public class Adresse {

    private long id;
    private long utilisateurId;
    private String libelle;
    private String rue;
    private String ville;
    private String region;
    private String pays;
    private String telephone;
    private boolean parDefaut;

    public Adresse() {
    }

    public Adresse(long utilisateurId, String libelle, String rue, String ville,
                   String region, String pays, boolean parDefaut) {
        this.utilisateurId = utilisateurId;
        this.libelle = libelle;
        this.rue = rue;
        this.ville = ville;
        this.region = region;
        this.pays = pays;
        this.parDefaut = parDefaut;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getUtilisateurId() { return utilisateurId; }
    public void setUtilisateurId(long utilisateurId) { this.utilisateurId = utilisateurId; }

    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }

    public String getRue() { return rue; }
    public void setRue(String rue) { this.rue = rue; }

    public String getVille() { return ville; }
    public void setVille(String ville) { this.ville = ville; }

    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }

    public String getPays() { return pays; }
    public void setPays(String pays) { this.pays = pays; }

    public String getTelephone() { return telephone; }
    public void setTelephone(String telephone) { this.telephone = telephone; }

    public boolean isParDefaut() { return parDefaut; }
    public void setParDefaut(boolean parDefaut) { this.parDefaut = parDefaut; }
}