package com.placemarche.ui;

import com.placemarche.modele.EvenementSuivi;
import com.placemarche.modele.LigneVue;
import com.placemarche.modele.SousCommandeVue;
import com.placemarche.modele.StatutSousCommande;
import com.placemarche.service.ExpeditionService;
import com.placemarche.ui.impression.ApercuImpression;
import com.placemarche.ui.impression.Documents;
import com.placemarche.util.Formats;

import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.List;

/** EF-18, 25, 26, 32 : traitement des sous-commandes, expédition, suivi, bon de préparation et étiquette. */
public class VueSousCommandes extends Vue {

    private final SelecteurBoutique boutique = new SelecteurBoutique();
    private final JComboBox<Object> filtre = new JComboBox<>();
    private final ModeleTableau<SousCommandeVue> modele = new ModeleTableau<>(
            ModeleTableau.<SousCommandeVue>texte("Commande", SousCommandeVue::numeroCommande),
            ModeleTableau.<SousCommandeVue>dateHeure("Date", SousCommandeVue::dateCommande),
            ModeleTableau.<SousCommandeVue>texte("Client", SousCommandeVue::clientNom),
            ModeleTableau.<SousCommandeVue>texte("Statut", s -> VueCommandes.libelle(s.statut())),
            ModeleTableau.<SousCommandeVue>montant("Sous-total", SousCommandeVue::sousTotal),
            ModeleTableau.<SousCommandeVue>montant("Commission", SousCommandeVue::totalCommission),
            ModeleTableau.<SousCommandeVue>montant("Net vendeur", SousCommandeVue::montantNet));
    private final JTable table = ModeleTableau.table(modele);
    private final ModeleTableau<LigneVue> lignes = new ModeleTableau<>(
            ModeleTableau.<LigneVue>texte("Article", LigneVue::produitNom),
            ModeleTableau.<LigneVue>entier("Quantité", LigneVue::quantite),
            ModeleTableau.<LigneVue>montant("Prix unitaire", LigneVue::prixUnitaire),
            ModeleTableau.<LigneVue>montant("Commission", LigneVue::commission),
            ModeleTableau.<LigneVue>montant("Net", LigneVue::montantNet));
    private final JTable tableLignes = ModeleTableau.table(lignes);

    public VueSousCommandes(FenetrePrincipale fenetre) {
        super(fenetre);
        filtre.addItem("Tous les statuts");
        for (StatutSousCommande s : StatutSousCommande.values()) {
            filtre.addItem(s);
        }
        JPanel haut = new JPanel(new BorderLayout());
        haut.setOpaque(false);
        haut.add(Theme.titre("Sous-commandes à traiter"), BorderLayout.NORTH);
        haut.add(Theme.barre(new JLabel("Boutique"), boutique, new JLabel("Statut"), filtre), BorderLayout.CENTER);
        add(haut, BorderLayout.NORTH);

        JPanel bas = new JPanel(new BorderLayout());
        bas.setOpaque(false);
        bas.add(new JScrollPane(tableLignes), BorderLayout.CENTER);
        JPanel haute = new JPanel(new BorderLayout());
        haute.setOpaque(false);
        haute.add(new JScrollPane(table), BorderLayout.CENTER);
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, haute, bas);
        split.setResizeWeight(0.6);
        split.setOpaque(false);
        add(split, BorderLayout.CENTER);

        add(Theme.barre(Theme.boutonPrincipal("Commencer la préparation", this::preparer),
                Theme.boutonPrincipal("Expédier…", this::expedier),
                Theme.bouton("Suivi", this::suivi), Theme.bouton("Avancer le suivi (transporteur simulé)", this::avancer),
                Theme.bouton("Bon de préparation", this::bon), Theme.bouton("Étiquette", this::etiquette)),
                BorderLayout.SOUTH);
        boutique.addActionListener(e -> charger());
        filtre.addActionListener(e -> charger());
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                detail();
            }
        });
    }

    @Override
    public void actualiser() {
        boutique.charger(this, this::charger);
    }

    private void charger() {
        if (boutique.courante() == null) {
            modele.setDonnees(List.of());
            lignes.setDonnees(List.of());
            return;
        }
        long id = boutique.courante().getId();
        StatutSousCommande statut = filtre.getSelectedItem() instanceof StatutSousCommande s ? s : null;
        Taches.lancer(this, () -> services().consultation.sousCommandesDeLaBoutique(moi(), id, statut, 1, 50), l -> {
            modele.setDonnees(l);
            lignes.setDonnees(new ArrayList<>());
        });
    }

    private void detail() {
        SousCommandeVue s = modele.selection(table);
        if (s != null) {
            Taches.lancer(this, () -> services().consultation.lignesDeMaSousCommande(moi(), s.id()),
                    lignes::setDonnees);
        }
    }

    private SousCommandeVue choisie() {
        SousCommandeVue s = modele.selection(table);
        if (s == null) {
            Messages.info(this, "Sélectionnez une sous-commande.");
        }
        return s;
    }

    private void preparer() {
        SousCommandeVue s = choisie();
        if (s != null) {
            Taches.lancer(this, () -> services().expeditions.commencerPreparation(moi(), s.id()), r -> charger());
        }
    }

    private void expedier() {
        SousCommandeVue s = choisie();
        if (s == null) {
            return;
        }
        JTextField transporteur = new JTextField("DHL", 18);
        JTextField numero = new JTextField(18);
        Formulaire f = new Formulaire();
        f.ajouter("Transporteur", transporteur);
        f.ajouter("Numéro de suivi", numero);
        JDialog dialogue = new JDialog(fenetre, "Expédier la sous-commande " + s.numeroCommande(), true);
        f.ajouterLigne(Theme.boutonPrincipal("Créer l'expédition", () ->
                Taches.lancer(dialogue, () -> services().expeditions.expedier(moi(), s.id(), transporteur.getText(),
                        numero.getText()), r -> {
                    dialogue.dispose();
                    charger();
                }, erreur -> f.signaler(dialogue, erreur))));
        JPanel corps = new JPanel(new BorderLayout());
        corps.setBorder(Theme.marge(14));
        corps.add(f, BorderLayout.CENTER);
        dialogue.setContentPane(corps);
        dialogue.pack();
        dialogue.setLocationRelativeTo(fenetre);
        dialogue.setVisible(true);
    }

    private void suivi() {
        SousCommandeVue s = choisie();
        if (s == null) {
            return;
        }
        Taches.lancer(this, () -> services().expeditions.suivi(moi(), s.id()), suivi -> {
            JTextArea zone = new JTextArea(10, 42);
            zone.setEditable(false);
            if (suivi.isEmpty()) {
                zone.setText("Pas encore d'expédition pour cette sous-commande.");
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
            JOptionPane.showMessageDialog(this, new JScrollPane(zone), "Suivi du colis", JOptionPane.PLAIN_MESSAGE);
        });
    }

    private void avancer() {
        SousCommandeVue s = choisie();
        if (s != null) {
            Taches.lancer(this, () -> services().expeditions.avancerSuivi(moi(), s.id()), e -> {
                Messages.info(this, "Événement du transporteur : " + e.statut() + " — " + e.description());
                charger();
            });
        }
    }

    private void bon() {
        SousCommandeVue s = choisie();
        if (s != null) {
            Taches.lancer(this, () -> Documents.bonDePreparation(services().consultation.bonDePreparation(moi(),
                    s.id())), doc -> ApercuImpression.afficher(this, doc));
        }
    }

    private void etiquette() {
        SousCommandeVue s = choisie();
        if (s != null) {
            Taches.lancer(this, () -> Documents.etiquette(services().consultation.etiquetteExpedition(moi(), s.id())),
                    doc -> ApercuImpression.afficher(this, doc));
        }
    }
}
