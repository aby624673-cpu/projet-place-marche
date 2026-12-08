package com.placemarche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Panier {

    private long id;
    private long utilisateurId;
    private LocalDateTime dateMaj;
    private List<LignePanier> lignes = new ArrayList<>();

    public Panier() {
    }

    public Panier(long utilisateurId) {
        this.utilisateurId = utilisateurId;
    }

    // RG-04 : la quantité ne peut pas dépasser le stock disponible
    public void ajouter(Offre offre, int qte) {
        if (qte <= 0) {
            throw new IllegalArgumentException("La quantité doit être positive.");
        }
        for (LignePanier ligne : lignes) {
            if (ligne.getOffreId() == offre.getId()) {
                int nouvelleQte = ligne.getQuantite() + qte;
                if (nouvelleQte > offre.stockDisponible()) {
                    throw new StockInsuffisantException("Stock insuffisant : seulement "
                            + offre.stockDisponible() + " disponible(s).");
                }
                ligne.setQuantite(nouvelleQte);
                return;
            }
        }
        if (qte > offre.stockDisponible()) {
            throw new StockInsuffisantException("Stock insuffisant : seulement "
                    + offre.stockDisponible() + " disponible(s).");
        }
        LignePanier ligne = new LignePanier();
        ligne.setPanierId(id);
        ligne.setOffre(offre);
        ligne.setQuantite(qte);
        lignes.add(ligne);
    }

    public void retirer(Offre offre) {
        lignes.removeIf(ligne -> ligne.getOffreId() == offre.getId());
    }

    public BigDecimal total() {
        BigDecimal somme = BigDecimal.ZERO;
        for (LignePanier ligne : lignes) {
            if (ligne.getOffre() != null) {
                somme = somme.add(ligne.getOffre().getPrix()
                        .multiply(BigDecimal.valueOf(ligne.getQuantite())));
            }
        }
        return somme;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getUtilisateurId() { return utilisateurId; }
    public void setUtilisateurId(long utilisateurId) { this.utilisateurId = utilisateurId; }

    public LocalDateTime getDateMaj() { return dateMaj; }
    public void setDateMaj(LocalDateTime dateMaj) { this.dateMaj = dateMaj; }

    public List<LignePanier> getLignes() { return lignes; }
    public void setLignes(List<LignePanier> lignes) { this.lignes = lignes; }
}
