package com.placemarche.ui;

import com.placemarche.modele.Boutique;
import com.placemarche.modele.StatutBoutique;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JList;
import java.awt.Component;
import java.util.List;
import java.util.stream.Collectors;

/** Liste des boutiques validées du vendeur connecté. */
public class SelecteurBoutique extends JComboBox<Boutique> {

    public SelecteurBoutique() {
        setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean s, boolean f) {
                return super.getListCellRendererComponent(l, v == null ? "(aucune boutique validée)"
                        : ((Boutique) v).getNom(), i, s, f);
            }
        });
    }

    public void charger(Vue vue, Runnable apres) {
        Taches.lancer(vue, () -> vue.services().boutiques.mesBoutiques(vue.moi()), liste -> {
            Boutique choisie = courante();
            List<Boutique> validees = liste.stream().filter(b -> b.getStatut() == StatutBoutique.VALIDEE)
                    .collect(Collectors.toList());
            removeAllItems();
            for (Boutique b : validees) {
                addItem(b);
            }
            if (choisie != null) {
                for (Boutique b : validees) {
                    if (b.getId() == choisie.getId()) {
                        setSelectedItem(b);
                    }
                }
            }
            apres.run();
        });
    }

    public Boutique courante() {
        return (Boutique) getSelectedItem();
    }
}
