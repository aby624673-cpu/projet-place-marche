package com.placemarche.ui;

import com.placemarche.modele.Avis;
import com.placemarche.modele.Commande;
import com.placemarche.modele.EvenementSuivi;
import com.placemarche.modele.LigneVue;
import com.placemarche.modele.SousCommandeVue;
import com.placemarche.modele.StatutCommande;
import com.placemarche.modele.StatutSousCommande;
import com.placemarche.service.ExpeditionService;
import com.placemarche.ui.impression.ApercuImpression;
import com.placemarche.ui.impression.Documents;
import com.placemarche.util.Formats;

import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** EF-18, 19, 27, 28 : historique, détail, annulation, suivi des colis, avis, facture. */
public class VueCommandes extends Vue {

    private final ModeleTableau<Commande> commandes = new ModeleTableau<>(
            ModeleTableau.<Commande>texte("Numéro", Commande::getNumero),
            ModeleTableau.<Commande>dateHeure("Date", Commande::getDateCreation),
            ModeleTableau.<Commande>texte("Statut", c -> libelle(c.getStatut())),
            ModeleTableau.<Commande>montant("Total", Commande::getTotal));
    private final JTable tableCommandes = ModeleTableau.table(commandes);
    private final ModeleTableau<LigneVue> lignes = new ModeleTableau<>(
            ModeleTableau.<LigneVue>texte("Article", LigneVue::produitNom),
            ModeleTableau.<LigneVue>texte("Vendeur", LigneVue::boutiqueNom),
            ModeleTableau.<LigneVue>entier("Qté", LigneVue::quantite),
            ModeleTableau.<LigneVue>montant("Prix unitaire", LigneVue::prixUnitaire),
            ModeleTableau.<LigneVue>montant("Total", LigneVue::sousTotal));
    private final JTable tableLignes = ModeleTableau.table(lignes);
    private final ModeleTableau<SousCommandeVue> colis = new ModeleTableau<>(
            ModeleTableau.<SousCommandeVue>texte("Colis du vendeur", SousCommandeVue::boutiqueNom),
            ModeleTableau.<SousCommandeVue>texte("Statut", s -> libelle(s.statut())),
            ModeleTableau.<SousCommandeVue>montant("Sous-total", SousCommandeVue::sousTotal));
    private final JTable tableColis = ModeleTableau.table(colis);
    private final Map<Long, SousCommandeVue> parSousCommande = new HashMap<>();
    private final JLabel pageLabel = new JLabel("Page 1");
    private int page = 1;

    public VueCommandes(FenetrePrincipale fenetre) {
        super(fenetre);
        add(Theme.titre("Mes commandes"), BorderLayout.NORTH);

        JPanel haut = new JPanel(new BorderLayout());
        haut.setOpaque(false);
        haut.add(new JScrollPane(tableCommandes), BorderLayout.CENTER);
        haut.add(Theme.barre(Theme.bouton("◀", () -> aller(page - 1)), pageLabel, Theme.bouton("▶", () -> aller(page + 1)),
                Theme.boutonPrincipal("Payer", this::payer), Theme.bouton("Annuler la commande", this::annuler),
                Theme.bouton("Facture", this::facture)), BorderLayout.SOUTH);

        JPanel details = new JPanel(new GridLayout(1, 2, 8, 0));
        details.setOpaque(false);
        JPanel gauche = new JPanel(new BorderLayout());
        gauche.setOpaque(false);
        gauche.add(Theme.sousTitre("Articles"), BorderLayout.NORTH);
        gauche.add(new JScrollPane(tableLignes), BorderLayout.CENTER);
        gauche.add(Theme.barre(Theme.bouton("Donner un avis", this::avis)), BorderLayout.SOUTH);
        JPanel droite = new JPanel(new BorderLayout());
        droite.setOpaque(false);
        droite.add(Theme.sousTitre("Colis"), BorderLayout.NORTH);
        droite.add(new JScrollPane(tableColis), BorderLayout.CENTER);
        droite.add(Theme.barre(Theme.bouton("Suivre le colis", this::suivre)), BorderLayout.SOUTH);
        details.add(gauche);
        details.add(droite);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, haut, details);
        split.setResizeWeight(0.45);
        split.setOpaque(false);
        add(split, BorderLayout.CENTER);
        tableCommandes.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                chargerDetail();
            }
        });
    }

    static String libelle(StatutCommande s) {
        return switch (s) {
            case EN_ATTENTE -> "En attente de paiement";
            case PAYEE -> "Payée";
            case EXPIREE -> "Expirée";
            case ANNULEE -> "Annulée";
            case LIVREE -> "Livrée";
        };
    }

    static String libelle(StatutSousCommande s) {
        return switch (s) {
            case EN_ATTENTE -> "En attente de paiement";
            case PAYEE -> "Payée";
            case EN_PREPARATION -> "En préparation";
            case EXPEDIEE -> "Expédiée";
            case LIVREE -> "Livrée";
            case ANNULEE -> "Annulée";
        };
    }

    @Override
    public void actualiser() {
        aller(1);
    }

    private void aller(int numero) {
        if (numero < 1) {
            return;
        }
        Taches.lancer(this, () -> services().commandes.mesCommandes(moi(), numero, 20), liste -> {
            if (liste.isEmpty() && numero > 1) {
                return;
            }
            page = numero;
            pageLabel.setText("Page " + page);
            commandes.setDonnees(liste);
            lignes.setDonnees(List.of());
            colis.setDonnees(List.of());
        });
    }

    private void chargerDetail() {
        Commande c = commandes.selection(tableCommandes);
        if (c == null) {
            return;
        }
        Taches.lancer(this, () -> new Object[]{services().consultation.lignesDeMaCommande(moi(), c.getId()),
                services().consultation.sousCommandesDeMaCommande(moi(), c.getId())}, r -> {
            @SuppressWarnings("unchecked")
            List<LigneVue> l = (List<LigneVue>) r[0];
            @SuppressWarnings("unchecked")
            List<SousCommandeVue> s = (List<SousCommandeVue>) r[1];
            lignes.setDonnees(l);
            colis.setDonnees(s);
            parSousCommande.clear();
            for (SousCommandeVue v : s) {
                parSousCommande.put(v.id(), v);
            }
        });
    }

    private Commande commandeChoisie() {
        Commande c = commandes.selection(tableCommandes);
        if (c == null) {
            Messages.info(this, "Sélectionnez d'abord une commande.");
        }
        return c;
    }

    private void payer() {
        Commande c = commandeChoisie();
        if (c == null) {
            return;
        }
        if (c.getStatut() != StatutCommande.EN_ATTENTE) {
            Messages.info(this, "Cette commande n'est pas en attente de paiement.");
            return;
        }
        new DialoguePaiement(fenetre, c, this::actualiser).setVisible(true);
    }

    private void annuler() {
        Commande c = commandeChoisie();
        if (c == null) {
            return;
        }
        String suite = c.getStatut() == StatutCommande.PAYEE ? "\nVous serez remboursé(e) intégralement." : "";
        if (Messages.confirmer(this, "Annuler définitivement la commande " + c.getNumero() + " ?" + suite)) {
            Taches.lancer(this, () -> services().commandes.annuler(moi(), c.getId()), r -> {
                Messages.info(this, "Commande annulée.");
                actualiser();
            });
        }
    }

    private void facture() {
        Commande c = commandeChoisie();
        if (c == null) {
            return;
        }
        Taches.lancer(this, () -> Documents.facture(services().consultation.facture(moi(), c.getId())),
                doc -> ApercuImpression.afficher(this, doc));
    }

    private void suivre() {
        SousCommandeVue s = colis.selection(tableColis);
        if (s == null) {
            Messages.info(this, "Sélectionnez un colis.");
            return;
        }
        Taches.lancer(this, () -> services().expeditions.suivi(moi(), s.id()), suivi -> {
            JTextArea zone = new JTextArea(10, 42);
            zone.setEditable(false);
            if (suivi.isEmpty()) {
                zone.setText("Ce colis n'a pas encore été expédié par le vendeur (" + libelle(s.statut()) + ").");
            } else {
                ExpeditionService.Suivi v = suivi.get();
                StringBuilder sb = new StringBuilder(v.expedition().transporteur() + " — n° "
                        + v.expedition().numeroSuivi() + "\n\n");
                for (EvenementSuivi e : v.evenements()) {
                    sb.append(Formats.dateHeure(e.dateEvenement())).append("   ").append(e.statut()).append(" — ")
                            .append(e.description()).append('\n');
                }
                zone.setText(sb.toString());
            }
            JOptionPane.showMessageDialog(this, new JScrollPane(zone), "Suivi du colis " + s.boutiqueNom(),
                    JOptionPane.PLAIN_MESSAGE);
        });
    }

    private void avis() {
        LigneVue l = lignes.selection(tableLignes);
        if (l == null) {
            Messages.info(this, "Sélectionnez l'article à noter.");
            return;
        }
        SousCommandeVue s = parSousCommande.get(l.sousCommandeId());
        if (s == null || s.statut() != StatutSousCommande.LIVREE) {
            Messages.info(this, "Vous pourrez donner votre avis une fois l'article livré.");
            return;
        }
        JSpinner note = new JSpinner(new SpinnerNumberModel(5, 1, 5, 1));
        JTextArea commentaire = new JTextArea(4, 30);
        JPanel panneau = new JPanel(new BorderLayout(4, 4));
        panneau.add(Theme.barre(new JLabel("Note (1 à 5)"), note), BorderLayout.NORTH);
        panneau.add(new JScrollPane(commentaire), BorderLayout.CENTER);
        if (JOptionPane.showConfirmDialog(this, panneau, "Votre avis sur « " + l.produitNom() + " »",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            Taches.lancer(this, () -> services().avis.donner(moi(), l.ligneId(), (Integer) note.getValue(),
                    commentaire.getText()), a -> Messages.info(this, "Merci pour votre avis !"));
        }
    }
}
