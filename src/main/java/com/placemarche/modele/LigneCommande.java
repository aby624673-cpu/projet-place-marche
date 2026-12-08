package com.placemarche.modele;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class LigneCommande {

    private long id;
    private long sousCommandeId;
    private long offreId;
    private int quantite;
    private BigDecimal prixUnitaire = BigDecimal.ZERO;     // figé (RG-05)
    private BigDecimal tauxCommission = BigDecimal.ZERO;
    private BigDecimal commission = BigDecimal.ZERO;
    private BigDecimal montantNet = BigDecimal.ZERO;

    public LigneCommande() {
    }

    public LigneCommande(long offreId, int quantite, BigDecimal prixUnitaire,
                         BigDecimal tauxCommission) {
        this.offreId = offreId;
        this.quantite = quantite;
        this.prixUnitaire = prixUnitaire;
        this.tauxCommission = tauxCommission;
    }

    public BigDecimal sousTotal() {
        return prixUnitaire.multiply(BigDecimal.valueOf(quantite));
    }

    // RG-09 : commission = prix x quantité x taux ; net = sous-total - commission
    public BigDecimal calculerCommission() {
        commission = sousTotal().multiply(tauxCommission).setScale(2, RoundingMode.HALF_UP);
        montantNet = sousTotal().subtract(commission);
        return commission;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getSousCommandeId() { return sousCommandeId; }
    public void setSousCommandeId(long sousCommandeId) { this.sousCommandeId = sousCommandeId; }

    public long getOffreId() { return offreId; }
    public void setOffreId(long offreId) { this.offreId = offreId; }

    public int getQuantite() { return quantite; }
    public void setQuantite(int quantite) { this.quantite = quantite; }

    public BigDecimal getPrixUnitaire() { return prixUnitaire; }
    public void setPrixUnitaire(BigDecimal prixUnitaire) { this.prixUnitaire = prixUnitaire; }

    public BigDecimal getTauxCommission() { return tauxCommission; }
    public void setTauxCommission(BigDecimal tauxCommission) { this.tauxCommission = tauxCommission; }

    public BigDecimal getCommission() { return commission; }
    public void setCommission(BigDecimal commission) { this.commission = commission; }

    public BigDecimal getMontantNet() { return montantNet; }
    public void setMontantNet(BigDecimal montantNet) { this.montantNet = montantNet; }
}
