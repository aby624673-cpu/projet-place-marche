package com.placemarche.ui;

import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Modèle de tableau générique : une colonne = un titre, un type (pour le tri) et une fonction d'extraction. */
public class ModeleTableau<T> extends AbstractTableModel {

    public record Colonne<T>(String titre, Class<?> type, Function<T, Object> valeur) {
    }

    private final List<Colonne<T>> colonnes;
    private List<T> lignes = new ArrayList<>();

    @SafeVarargs
    public ModeleTableau(Colonne<T>... colonnes) {
        this.colonnes = List.of(colonnes);
    }

    public static <T> Colonne<T> texte(String titre, Function<T, Object> f) {
        return new Colonne<>(titre, String.class, f);
    }

    public static <T> Colonne<T> montant(String titre, Function<T, Object> f) {
        return new Colonne<>(titre, BigDecimal.class, f);
    }

    public static <T> Colonne<T> entier(String titre, Function<T, Object> f) {
        return new Colonne<>(titre, Integer.class, f);
    }

    public static <T> Colonne<T> dateHeure(String titre, Function<T, Object> f) {
        return new Colonne<>(titre, LocalDateTime.class, f);
    }

    public void setDonnees(List<T> donnees) {
        this.lignes = new ArrayList<>(donnees);
        fireTableDataChanged();
    }

    public T ligne(int indexModele) {
        return lignes.get(indexModele);
    }

    /** Ligne sélectionnée dans la table (tient compte du tri), ou null. */
    public T selection(JTable table) {
        int vue = table.getSelectedRow();
        return vue < 0 ? null : lignes.get(table.convertRowIndexToModel(vue));
    }

    @Override
    public int getRowCount() {
        return lignes.size();
    }

    @Override
    public int getColumnCount() {
        return colonnes.size();
    }

    @Override
    public String getColumnName(int c) {
        return colonnes.get(c).titre();
    }

    @Override
    public Class<?> getColumnClass(int c) {
        return colonnes.get(c).type();
    }

    @Override
    public Object getValueAt(int ligne, int colonne) {
        return colonnes.get(colonne).valeur().apply(lignes.get(ligne));
    }

    /** Branche l'affichage des montants (12 500 FCFA) et des dates (jj/mm/aaaa) sur la table. */
    public static JTable table(ModeleTableau<?> modele) {
        JTable table = new JTable(modele);
        Theme.styler(table);
        table.setDefaultRenderer(BigDecimal.class, new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object v) {
                setText(v == null ? "" : com.placemarche.util.Formats.montant((BigDecimal) v));
                setHorizontalAlignment(SwingConstants.RIGHT);
            }
        });
        table.setDefaultRenderer(LocalDateTime.class, new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object v) {
                setText(v == null ? "" : com.placemarche.util.Formats.dateHeure((LocalDateTime) v));
            }
        });
        table.setDefaultRenderer(LocalDate.class, new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object v) {
                setText(v == null ? "" : com.placemarche.util.Formats.date((LocalDate) v));
            }
        });
        table.setDefaultRenderer(Integer.class, new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object v) {
                setText(v == null ? "" : v.toString());
                setHorizontalAlignment(SwingConstants.RIGHT);
            }
        });
        return table;
    }
}
