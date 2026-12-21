package com.placemarche.ui.impression;

import com.placemarche.modele.Adresse;
import com.placemarche.modele.DocFacture;
import com.placemarche.modele.DocSousCommande;
import com.placemarche.modele.LigneReleve;
import com.placemarche.modele.LigneVue;
import com.placemarche.modele.ReleveVendeur;
import com.placemarche.modele.Utilisateur;
import com.placemarche.util.Formats;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Fabrique des quatre documents commerciaux : facture, bon de préparation, étiquette d'expédition, relevé vendeur. */
public final class Documents {

    private Documents() {
    }

    public static DocumentCommercial facture(DocFacture f) {
        DocumentCommercial d = new DocumentCommercial("FACTURE", "FAC-" + f.commande().getNumero().substring(4),
                Formats.date(LocalDateTime.now()));
        d.bloc("Client", f.client().getNom(), f.client().getEmail(), valeur(f.client().getTelephone()));
        d.bloc("Livraison", lignesAdresse(f.adresse()).toArray(new String[0]));
        d.colonne("Article", 4.2, false).colonne("Vendeur", 2.4, false).colonne("Qté", 0.8, true)
                .colonne("Prix unitaire", 1.8, true).colonne("Total", 1.9, true);
        BigDecimal total = BigDecimal.ZERO;
        for (LigneVue l : f.lignes()) {
            d.ligne(l.produitNom() + " (" + l.etat().name().toLowerCase() + ")", l.boutiqueNom(),
                    String.valueOf(l.quantite()), Formats.montant(l.prixUnitaire()), Formats.montant(l.sousTotal()));
            total = total.add(l.sousTotal());
        }
        d.total("Commande n°", f.commande().getNumero());
        d.total("TOTAL À PAYER TTC", Formats.montant(total));
        if (f.paiement() != null) {
            d.note("Payé le " + Formats.date(f.paiement().datePaiement()) + " — transaction " + f.paiement().idTransaction());
        }
        d.note("Commande passée le " + Formats.date(f.commande().getDateCreation()) + ". Merci de votre confiance.");
        return d;
    }

    public static DocumentCommercial bonDePreparation(DocSousCommande s) {
        DocumentCommercial d = new DocumentCommercial("BON DE PRÉPARATION",
                "BP-" + s.sousCommande().numeroCommande().substring(4) + "-" + s.sousCommande().id(),
                Formats.date(LocalDateTime.now()));
        d.bloc("Boutique", s.sousCommande().boutiqueNom(), "Commande " + s.sousCommande().numeroCommande(),
                "Passée le " + Formats.date(s.sousCommande().dateCommande()));
        d.bloc("À livrer à", destinataire(s));
        d.colonne("Article", 5.5, false).colonne("État", 1.4, false).colonne("Quantité", 1.2, true)
                .colonne("Prélevé ✓", 1.2, true);
        int articles = 0;
        for (LigneVue l : s.lignes()) {
            d.ligne(l.produitNom(), l.etat().name().toLowerCase(), String.valueOf(l.quantite()), "[   ]");
            articles += l.quantite();
        }
        d.total("Nombre d'articles à préparer", String.valueOf(articles));
        d.note("Vérifiez l'état et la quantité de chaque article avant emballage.");
        return d;
    }

    public static DocumentCommercial etiquette(DocSousCommande s) {
        String suivi = s.expedition().numeroSuivi();
        DocumentCommercial d = new DocumentCommercial("ÉTIQUETTE D'EXPÉDITION", "ET-" + suivi,
                Formats.date(s.expedition().dateExpedition()));
        d.bloc("Expéditeur", s.sousCommande().boutiqueNom(), "Commande " + s.sousCommande().numeroCommande());
        d.bloc("Destinataire", destinataire(s));
        d.bloc("Transport", "Transporteur : " + s.expedition().transporteur(), "N° de suivi : " + suivi);
        d.colonne("Contenu du colis", 6, false).colonne("Quantité", 1.2, true);
        int colis = 0;
        for (LigneVue l : s.lignes()) {
            d.ligne(l.produitNom(), String.valueOf(l.quantite()));
            colis += l.quantite();
        }
        d.total("Nombre d'articles", String.valueOf(colis));
        return d;
    }

    public static DocumentCommercial releve(ReleveVendeur r) {
        DocumentCommercial d = new DocumentCommercial("RELEVÉ VENDEUR",
                "REL-" + r.boutiqueId() + "-" + r.du().toString().replace("-", ""), Formats.date(LocalDate.now()));
        d.bloc("Boutique", r.boutiqueNom(), "Reversement : " + valeur(r.coordonneesReversement()));
        d.bloc("Période", "Du " + Formats.date(r.du()), "Au " + Formats.date(r.au()));
        d.colonne("Date", 1.4, false).colonne("Commande", 2.6, false).colonne("Article", 3.4, false)
                .colonne("Qté", 0.7, true).colonne("Brut", 1.5, true).colonne("Commission", 1.5, true)
                .colonne("Net", 1.5, true);
        for (LigneReleve l : r.lignes()) {
            d.ligne(Formats.date(l.date()), l.numeroCommande(), l.produit(), String.valueOf(l.quantite()),
                    Formats.montant(l.brut()), Formats.montant(l.commission()), Formats.montant(l.net()));
        }
        d.total("Chiffre d'affaires brut", Formats.montant(r.brut()));
        d.total("Commissions de la plateforme", "- " + Formats.montant(r.commissions()));
        d.total("MONTANT NET À REVERSER", Formats.montant(r.net()));
        return d;
    }

    private static String[] destinataire(DocSousCommande s) {
        List<String> l = new ArrayList<>();
        l.add(s.client() == null ? s.sousCommande().clientNom() : s.client().getNom());
        l.addAll(lignesAdresse(s.adresse()));
        if (s.client() != null && s.client().getTelephone() != null) {
            l.add("Tél. " + s.client().getTelephone());
        }
        return l.toArray(new String[0]);
    }

    private static List<String> lignesAdresse(Adresse a) {
        List<String> l = new ArrayList<>();
        if (a == null) {
            l.add("(adresse indisponible)");
            return l;
        }
        l.add(a.getRue());
        l.add(a.getVille() + (a.getRegion() == null ? "" : ", " + a.getRegion()));
        l.add(a.getPays());
        return l;
    }

    private static String valeur(String s) {
        return s == null || s.isBlank() ? "—" : s;
    }
}
