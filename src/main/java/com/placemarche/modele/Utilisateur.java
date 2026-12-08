package com.placemarche.modele;

import java.time.LocalDateTime;

import com.placemarche.util.MotDePasseUtil;

public class Utilisateur {

    private long id;
    private String nom;
    private String email;
    private String motDePasseHash;
    private String sel;
    private String telephone;
    private Role role;
    private LocalDateTime dateCreation;

    // Constructeur vide : le DAO crée l'objet puis le remplit
    public Utilisateur() {
    }

    // Constructeur pour une inscription : id et dateCreation viennent de la base
    public Utilisateur(String nom, String email, String motDePasseHash,
                       String sel, String telephone, Role role) {
        this.nom = nom;
        this.email = email;
        this.motDePasseHash = motDePasseHash;
        this.sel = sel;
        this.telephone = telephone;
        this.role = role;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getMotDePasseHash() { return motDePasseHash; }
    public void setMotDePasseHash(String motDePasseHash) { this.motDePasseHash = motDePasseHash; }

    public String getSel() { return sel; }
    public void setSel(String sel) { this.sel = sel; }

    public String getTelephone() { return telephone; }
    public void setTelephone(String telephone) { this.telephone = telephone; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }

    // Sera complétée quand MotDePasseUtil existera (RG-15)
   public boolean verifierMotDePasse(String mdp) {
       return MotDePasseUtil.verifier(mdp, sel, motDePasseHash);
    }

    // Volontairement sans motDePasseHash ni sel : on ne les affiche jamais
    @Override
    public String toString() {
        return "Utilisateur{id=" + id + ", nom='" + nom + "', email='" + email
                + "', role=" + role + "}";
    }
} 
