package com.placemarche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Commande {

    private long id;
    private String numero;
    private long clientId;
    private long adresseLivraisonId;
    private StatutCommande statut = StatutCommande.EN_ATTENTE;
    private BigDecimal total = BigDecimal.ZERO;
    private LocalDateTime dateCreation;
    private LocalDateTime dateExpiration;
    private List<SousCommande> sousCommandes = new ArrayList<>();

    public Commande() {
    }

    public Commande(String numero, long clientId, long adresseLivraisonId) {
        this.numero = numero;
        this.clientId = clientId;
        this.adresseLivraisonId = adresseLivraisonId;
        this.dateCreation = LocalDateTime.now();
        this.dateExpiration = dateCreation.plusMinutes(15);   // RG-06
    }

    public BigDecimal calculerTotal() {
        BigDecimal somme = BigDecimal.ZERO;
        for (SousCommande sc : sousCommandes) {
            somme = somme.add(sc.getSousTotal());
        }
        this.total = somme;
        return somme;
    }

    // RG-06 : non payée au-delà de la date d'expiration
    public boolean estExpiree() {
        return statut == StatutCommande.EN_ATTENTE
                && LocalDateTime.now().isAfter(dateExpiration);
    }

    // RG-11 : aucune sous-commande EXPEDIEE ou LIVREE
    public boolean peutEtreAnnulee() {
        if (statut == StatutCommande.ANNULEE || statut == StatutCommande.EXPIREE
                || statut == StatutCommande.LIVREE) {
            return false;
        }
        for (SousCommande sc : sousCommandes) {
            if (sc.getStatut() == StatutSousCommande.EXPEDIEE
                    || sc.getStatut() == StatutSousCommande.LIVREE) {
                return false;
            }
        }
        return true;
    }

    // RG-12 : LIVREE quand toutes les sous-commandes le sont
    public void recalculerStatut() {
        if (sousCommandes.isEmpty()) {
            return;
        }
        for (SousCommande sc : sousCommandes) {
            if (sc.getStatut() != StatutSousCommande.LIVREE) {
                return;
            }
        }
        this.statut = StatutCommande.LIVREE;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getNumero() { return numero; }
    public void setNumero(String numero) { this.numero = numero; }

    public long getClientId() { return clientId; }
    public void setClientId(long clientId) { this.clientId = clientId; }

    public long getAdresseLivraisonId() { return adresseLivraisonId; }
    public void setAdresseLivraisonId(long adresseLivraisonId) { this.adresseLivraisonId = adresseLivraisonId; }

    public StatutCommande getStatut() { return statut; }
    public void setStatut(StatutCommande statut) { this.statut = statut; }

    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }

    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }

    public LocalDateTime getDateExpiration() { return dateExpiration; }
    public void setDateExpiration(LocalDateTime dateExpiration) { this.dateExpiration = dateExpiration; }

    public List<SousCommande> getSousCommandes() { return sousCommandes; }
    public void setSousCommandes(List<SousCommande> sousCommandes) { this.sousCommandes = sousCommandes; }
}