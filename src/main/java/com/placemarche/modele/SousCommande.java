package com.placemarche.modele;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class SousCommande {

    private long id;
    private long commandeId;
    private long boutiqueId;
    private StatutSousCommande statut = StatutSousCommande.EN_ATTENTE;
    private BigDecimal sousTotal = BigDecimal.ZERO;
    private BigDecimal totalCommission = BigDecimal.ZERO;
    private BigDecimal montantNet = BigDecimal.ZERO;
    private List<LigneCommande> lignes = new ArrayList<>();

    public SousCommande() {
    }

    public SousCommande(long boutiqueId) {
        this.boutiqueId = boutiqueId;
    }

    public void calculerMontants() {
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal commission = BigDecimal.ZERO;
        BigDecimal net = BigDecimal.ZERO;
        for (LigneCommande ligne : lignes) {
            ligne.calculerCommission();
            total = total.add(ligne.sousTotal());
            commission = commission.add(ligne.getCommission());
            net = net.add(ligne.getMontantNet());
        }
        this.sousTotal = total;
        this.totalCommission = commission;
        this.montantNet = net;
    }

    // RG-13 : EN_ATTENTE > PAYEE > EN_PREPARATION > EXPEDIEE > LIVREE.
    // L'annulation reste possible tant que rien n'est expédié (RG-11).
    public void changerStatut(StatutSousCommande nouveau) {
        boolean autorise = switch (statut) {
            case EN_ATTENTE -> nouveau == StatutSousCommande.PAYEE
                            || nouveau == StatutSousCommande.ANNULEE;
            case PAYEE -> nouveau == StatutSousCommande.EN_PREPARATION
                       || nouveau == StatutSousCommande.ANNULEE;
            case EN_PREPARATION -> nouveau == StatutSousCommande.EXPEDIEE
                                || nouveau == StatutSousCommande.ANNULEE;
            case EXPEDIEE -> nouveau == StatutSousCommande.LIVREE;
            case LIVREE, ANNULEE -> false;
        };
        if (!autorise) {
            throw new IllegalStateException("Transition interdite : " + statut + " vers " + nouveau);
        }
        this.statut = nouveau;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getCommandeId() { return commandeId; }
    public void setCommandeId(long commandeId) { this.commandeId = commandeId; }

    public long getBoutiqueId() { return boutiqueId; }
    public void setBoutiqueId(long boutiqueId) { this.boutiqueId = boutiqueId; }

    public StatutSousCommande getStatut() { return statut; }
    public void setStatut(StatutSousCommande statut) { this.statut = statut; }

    public BigDecimal getSousTotal() { return sousTotal; }
    public void setSousTotal(BigDecimal sousTotal) { this.sousTotal = sousTotal; }

    public BigDecimal getTotalCommission() { return totalCommission; }
    public void setTotalCommission(BigDecimal totalCommission) { this.totalCommission = totalCommission; }

    public BigDecimal getMontantNet() { return montantNet; }
    public void setMontantNet(BigDecimal montantNet) { this.montantNet = montantNet; }

    public List<LigneCommande> getLignes() { return lignes; }
    public void setLignes(List<LigneCommande> lignes) { this.lignes = lignes; }
}
