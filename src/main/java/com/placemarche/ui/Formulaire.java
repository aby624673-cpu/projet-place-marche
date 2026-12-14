package com.placemarche.ui;

import com.placemarche.modele.ValidationException;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.Map;

/** Formulaire en grille : chaque champ a son libellé et sa zone de message d'erreur juste en dessous. */
public class Formulaire extends JPanel {

    private final Map<String, JLabel> erreurs = new LinkedHashMap<>();
    private int ligne;

    public Formulaire() {
        super(new GridBagLayout());
        setOpaque(false);
    }

    public <T extends JComponent> T ajouter(String libelle, T champ) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = ligne;
        c.insets = new Insets(4, 4, 0, 8);
        c.anchor = GridBagConstraints.NORTHWEST;
        JLabel label = new JLabel(libelle);
        label.setFont(Theme.POLICE_GRAS);
        c.gridx = 0;
        add(label, c);
        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        add(champ, c);
        JLabel erreur = Theme.erreur();
        c.gridy = ligne + 1;
        c.insets = new Insets(0, 4, 2, 8);
        add(erreur, c);
        erreurs.put(normaliser(libelle), erreur);
        ligne += 2;
        return champ;
    }

    public void ajouterLigne(JComponent composant) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = ligne++;
        c.gridx = 0;
        c.gridwidth = 2;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(8, 4, 4, 4);
        add(composant, c);
    }

    public void effacerErreurs() {
        for (JLabel l : erreurs.values()) {
            l.setText(" ");
        }
    }

    /** Affiche l'erreur à côté du champ concerné. Renvoie false si l'erreur ne vise aucun champ de ce formulaire. */
    public boolean afficher(ValidationException e) {
        effacerErreurs();
        if (e == null || e.getChamp() == null) {
            return false;
        }
        String cible = normaliser(e.getChamp());
        for (Map.Entry<String, JLabel> entree : erreurs.entrySet()) {
            if (entree.getKey().equals(cible) || entree.getKey().contains(cible) || cible.contains(entree.getKey())) {
                entree.getValue().setText(e.getMessage());
                return true;
            }
        }
        return false;
    }

    /** Affiche l'erreur dans le formulaire si possible, sinon dans une boîte de dialogue. */
    public void signaler(java.awt.Component parent, Throwable erreur) {
        ValidationException v = Messages.champ(erreur);
        if (!afficher(v)) {
            Messages.erreur(parent, erreur);
        }
    }

    public void erreurSur(String libelle, String message) {
        JLabel l = erreurs.get(normaliser(libelle));
        if (l != null) {
            l.setText(message);
        }
    }

    private static String normaliser(String texte) {
        String sansAccents = Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sansAccents.toLowerCase().replaceAll("[^a-z0-9]", "");
    }
}
