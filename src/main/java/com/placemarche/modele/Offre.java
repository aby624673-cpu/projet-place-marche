package com.placemarche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Offre {

    private long id;
    private long produitId;
    private long boutiqueId;
    private EtatOffre etat = EtatOffre.NEUF;
    private BigDecimal prix;
    private int stockPhysique;
    private int stockReserve;
    private int seuilAlerte = 5;
    private boolean actif = true;
    private int version;                  // verrou optimiste (RG-07)
    private LocalDateTime dateCreation;

    public Offre() {
    }

    public Offre(long produitId, long boutiqueId, EtatOffre etat,
                 BigDecimal prix, int stockPhysique, int seuilAlerte) {
        this.produitId = produitId;
        this.boutiqueId = boutiqueId;
        this.etat = etat;
        this.prix = prix;
        this.stockPhysique = stockPhysique;
        this.seuilAlerte = seuilAlerte;
    }

    // RG-03 : disponible = physique - réservé (jamais stocké en base)
    public int stockDisponible() {
        return stockPhysique - stockReserve;
    }

    // À la création de la commande (EF-14)
    public void reserver(int qte) {
        if (qte <= 0) {
            throw new IllegalArgumentException("La quantité doit être positive.");
        }
        if (qte > stockDisponible()) {
            throw new StockInsuffisantException("Stock insuffisant : " + stockDisponible()
                    + " disponible(s), " + qte + " demandé(s).");
        }
        stockReserve += qte;
    }

    // À l'expiration ou à l'annulation (RG-06)
    public void liberer(int qte) {
        if (qte <= 0 || qte > stockReserve) {
            throw new IllegalArgumentException("Quantité à libérer invalide : " + qte);
        }
        stockReserve -= qte;
    }

    // Au paiement : le stock sort définitivement (EF-14)
    public void decrementer(int qte) {
        if (qte <= 0 || qte > stockReserve) {
            throw new IllegalArgumentException("Quantité à décrémenter invalide : " + qte);
        }
        stockReserve -= qte;
        stockPhysique -= qte;
    }

    // Alerte de stock bas (EF-15)
    public boolean estSousSeuil() {
        return stockDisponible() < seuilAlerte;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getProduitId() { return produitId; }
    public void setProduitId(long produitId) { this.produitId = produitId; }

    public long getBoutiqueId() { return boutiqueId; }
    public void setBoutiqueId(long boutiqueId) { this.boutiqueId = boutiqueId; }

    public EtatOffre getEtat() { return etat; }
    public void setEtat(EtatOffre etat) { this.etat = etat; }

    public BigDecimal getPrix() { return prix; }
    public void setPrix(BigDecimal prix) { this.prix = prix; }

    public int getStockPhysique() { return stockPhysique; }
    public void setStockPhysique(int stockPhysique) { this.stockPhysique = stockPhysique; }

    public int getStockReserve() { return stockReserve; }
    public void setStockReserve(int stockReserve) { this.stockReserve = stockReserve; }

    public int getSeuilAlerte() { return seuilAlerte; }
    public void setSeuilAlerte(int seuilAlerte) { this.seuilAlerte = seuilAlerte; }

    public boolean isActif() { return actif; }
    public void setActif(boolean actif) { this.actif = actif; }

    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }

    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }
}
