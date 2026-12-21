package com.placemarche.dao;

import com.placemarche.modele.CritereRecherche;
import com.placemarche.modele.EtatOffre;
import com.placemarche.modele.OffreVue;
import com.placemarche.modele.ProduitResume;
import com.placemarche.modele.Tri;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Recherche à facettes. Toutes les valeurs saisies passent par des paramètres (?) : aucune concaténation
 * de données utilisateur dans le SQL. Seuls des fragments fixes et des suites de « ? » sont assemblés.
 */
public class RechercheDaoJdbc implements RechercheDao {

    private static final String FROM = "FROM produit p JOIN offre o ON o.produit_id = p.id "
            + "JOIN boutique b ON b.id = o.boutique_id ";
    private static final String MATCH = "MATCH(p.nom, p.description) AGAINST (? IN BOOLEAN MODE)";
    // false : recherche par LIKE (campagne de mesure « sans optimisation », sans index FULLTEXT)
    private static final boolean FULLTEXT = com.placemarche.util.DatabaseUtil.proprieteBool("recherche.fulltext", true);
    private static final int LIGNES_FACETTES_MAX = 400;
    private static final int VALEURS_PAR_FACETTE = 12;

    /** WHERE construit pas à pas avec ses paramètres. */
    private static final class Filtre {
        final StringBuilder sql = new StringBuilder("o.actif = TRUE AND b.statut = 'VALIDEE' "
                + "AND (o.date_expiration IS NULL OR o.date_expiration > CURRENT_DATE)");
        final List<Object> params = new ArrayList<>();
        String termesFulltext;

        void et(String condition, Object... valeurs) {
            sql.append(" AND ").append(condition);
            for (Object v : valeurs) {
                params.add(v);
            }
        }

        void etDansListe(String colonne, java.util.Collection<?> valeurs) {
            if (valeurs.isEmpty()) {
                return;
            }
            sql.append(" AND ").append(colonne).append(" IN (").append("?,".repeat(valeurs.size()), 0,
                    valeurs.size() * 2 - 1).append(")");
            params.addAll(valeurs);
        }
    }

    // ------------------------------------------------------------------ requêtes

    @Override
    public List<ProduitResume> rechercher(Connection conn, CritereRecherche c) throws SQLException {
        Filtre f = filtre(c, true);
        StringBuilder sql = new StringBuilder("SELECT p.id, p.nom, p.marque, p.categorie_id, p.date_creation, "
                + "MIN(o.prix) AS prix_min, COUNT(o.id) AS nb_offres, "
                + "COALESCE((SELECT AVG(a.note) FROM avis a JOIN offre o2 ON o2.id = a.offre_id "
                + "WHERE o2.produit_id = p.id), 0) AS note_moy");
        List<Object> params = new ArrayList<>();
        boolean score = f.termesFulltext != null;
        if (score) {
            sql.append(", MAX(").append(MATCH).append(") AS score");
            params.add(f.termesFulltext);
        }
        sql.append(' ').append(FROM).append("WHERE ").append(f.sql).append(" GROUP BY p.id ORDER BY ");
        sql.append(ordre(c, score));
        params.addAll(f.params);
        sql.append(" LIMIT ?");
        params.add(c.getTaille());
        if (c.getApresId() == null) {
            sql.append(" OFFSET ?");
            params.add((c.getPage() - 1) * c.getTaille());
        }
        List<ProduitResume> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            lier(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(new ProduitResume(rs.getLong("id"), rs.getString("nom"), rs.getString("marque"),
                            rs.getLong("categorie_id"), rs.getBigDecimal("prix_min"), rs.getInt("nb_offres"),
                            rs.getDouble("note_moy"), rs.getTimestamp("date_creation").toLocalDateTime()));
                }
            }
        }
        return resultat;
    }

    @Override
    public long compter(Connection conn, CritereRecherche c) throws SQLException {
        CritereRecherche sansCurseur = c;
        Filtre f = filtre(sansCurseur, false);
        String sql = "SELECT COUNT(DISTINCT p.id) " + FROM + "WHERE " + f.sql;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            lier(ps, f.params);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    @Override
    public Map<String, Map<String, Long>> facettes(Connection conn, CritereRecherche c) throws SQLException {
        Filtre f = filtre(c, false);
        Map<String, Map<String, Long>> resultat = new LinkedHashMap<>();
        resultat.put("Marque", comptages(conn, "SELECT p.marque, COUNT(DISTINCT p.id) AS n " + FROM + "WHERE " + f.sql
                + " AND p.marque IS NOT NULL GROUP BY p.marque ORDER BY n DESC, p.marque LIMIT 30", f.params));
        resultat.put("Vendeur", comptages(conn, "SELECT b.nom, COUNT(DISTINCT p.id) AS n " + FROM + "WHERE " + f.sql
                + " GROUP BY b.id, b.nom ORDER BY n DESC, b.nom LIMIT 30", f.params));
        String sqlAttributs = "SELECT ap.nom, ap.valeur, COUNT(DISTINCT p.id) AS n " + FROM
                + "JOIN attribut_produit ap ON ap.produit_id = p.id WHERE " + f.sql
                + " GROUP BY ap.nom, ap.valeur ORDER BY ap.nom, n DESC, ap.valeur LIMIT " + LIGNES_FACETTES_MAX;
        try (PreparedStatement ps = conn.prepareStatement(sqlAttributs)) {
            lier(ps, f.params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Long> valeurs = resultat.computeIfAbsent(rs.getString(1), k -> new LinkedHashMap<>());
                    if (valeurs.size() < VALEURS_PAR_FACETTE) {
                        valeurs.put(rs.getString(2), rs.getLong(3));
                    }
                }
            }
        }
        return resultat;
    }

    @Override
    public List<OffreVue> offresDuProduit(Connection conn, long produitId) throws SQLException {
        String sql = "SELECT o.id, o.boutique_id, b.nom, o.etat, o.prix, (o.stock_physique - o.stock_reserve), "
                + "COALESCE(s.moyenne, 0), COALESCE(s.nb, 0), o.date_expiration FROM offre o JOIN boutique b ON b.id = o.boutique_id "
                + "LEFT JOIN (SELECT offre_id, AVG(note) AS moyenne, COUNT(*) AS nb FROM avis WHERE offre_id IN "
                + "(SELECT id FROM offre WHERE produit_id = ?) GROUP BY offre_id) s ON s.offre_id = o.id "
                + "WHERE o.produit_id = ? AND o.actif = TRUE AND b.statut = 'VALIDEE' "
                + "AND (o.date_expiration IS NULL OR o.date_expiration > CURRENT_DATE) ORDER BY o.prix, o.id";
        List<OffreVue> resultat = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, produitId);
            ps.setLong(2, produitId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(new OffreVue(rs.getLong(1), rs.getLong(2), rs.getString(3),
                            EtatOffre.valueOf(rs.getString(4)), rs.getBigDecimal(5), rs.getInt(6),
                            rs.getDouble(7), rs.getInt(8),
                            rs.getDate(9) == null ? null : rs.getDate(9).toLocalDate()));
                }
            }
        }
        return resultat;
    }

    @Override
    public double[] statistiquesAvis(Connection conn, long produitId) throws SQLException {
        String sql = "SELECT COALESCE(AVG(a.note), 0), COUNT(a.id) FROM avis a JOIN offre o ON o.id = a.offre_id "
                + "WHERE o.produit_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, produitId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new double[]{rs.getDouble(1), rs.getLong(2)};
            }
        }
    }

    // ------------------------------------------------------------------ construction

    private Filtre filtre(CritereRecherche c, boolean avecCurseur) {
        Filtre f = new Filtre();
        String texte = c.getTexte() == null ? "" : c.getTexte().trim();
        if (!texte.isEmpty()) {
            String fulltext = FULLTEXT ? termesFulltext(texte) : null;
            if (!FULLTEXT) {
                for (String mot : texte.split("[^\\p{L}\\p{N}]+")) {
                    if (!mot.isEmpty()) {
                        String motif = "%" + echapperLike(mot) + "%";
                        f.et("(p.nom LIKE ? ESCAPE '\\\\' OR p.description LIKE ? ESCAPE '\\\\')", motif, motif);
                    }
                }
            } else if (fulltext != null) {
                f.et(MATCH, fulltext);
                f.termesFulltext = fulltext;
            } else {
                // Mots trop courts pour l'index FULLTEXT : repli sur LIKE, avec échappement des jokers
                f.et("p.nom LIKE ? ESCAPE '\\\\'", "%" + echapperLike(texte) + "%");
            }
        }
        f.etDansListe("p.categorie_id", c.getCategorieIds());
        if (c.getPrixMin() != null) {
            f.et("o.prix >= ?", c.getPrixMin());
        }
        if (c.getPrixMax() != null) {
            f.et("o.prix <= ?", c.getPrixMax());
        }
        if (c.getBoutiqueId() != null) {
            f.et("o.boutique_id = ?", c.getBoutiqueId());
        }
        f.etDansListe("b.nom", c.getBoutiqueNoms());
        f.etDansListe("p.marque", c.getMarques());
        for (Map.Entry<String, Set<String>> attribut : c.getAttributs().entrySet()) {
            if (attribut.getValue().isEmpty()) {
                continue;
            }
            StringBuilder sous = new StringBuilder("EXISTS (SELECT 1 FROM attribut_produit ap WHERE "
                    + "ap.produit_id = p.id AND ap.nom = ? AND ap.valeur IN (");
            sous.append("?,".repeat(attribut.getValue().size()), 0, attribut.getValue().size() * 2 - 1).append("))");
            List<Object> valeurs = new ArrayList<>();
            valeurs.add(attribut.getKey());
            valeurs.addAll(attribut.getValue());
            f.et(sous.toString(), valeurs.toArray());
        }
        if (c.isDisponibleSeulement()) {
            f.et("o.stock_physique - o.stock_reserve > 0");
        }
        if (c.getNoteMin() != null) {
            f.et("(SELECT AVG(a.note) FROM avis a JOIN offre o2 ON o2.id = a.offre_id "
                    + "WHERE o2.produit_id = p.id) >= ?", c.getNoteMin());
        }
        if (avecCurseur && c.getApresId() != null) {
            f.et("p.id < ?", c.getApresId());
        }
        return f;
    }

    private String ordre(CritereRecherche c, boolean score) {
        Tri tri = c.getTri();
        // Le curseur (keyset) n'a de sens que pour l'ordre « nouveauté » (identifiant décroissant)
        if (c.getApresId() != null) {
            return "p.id DESC";
        }
        return switch (tri) {
            case PRIX_CROISSANT -> "prix_min ASC, p.id ASC";
            case PRIX_DECROISSANT -> "prix_min DESC, p.id DESC";
            case NOUVEAUTE -> "p.id DESC";
            case PERTINENCE -> score ? "score DESC, p.id DESC" : "nb_offres DESC, p.id DESC";
        };
    }

    /** Transforme la saisie en requête FULLTEXT booléenne sûre (+mot*), ou null si aucun mot exploitable. */
    static String termesFulltext(String texte) {
        StringBuilder sb = new StringBuilder();
        for (String mot : texte.split("[^\\p{L}\\p{N}]+")) {
            if (mot.length() >= 3) {
                if (sb.length() > 0) {
                    sb.append(' ');
                }
                sb.append('+').append(mot).append('*');
            }
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    static String echapperLike(String texte) {
        return texte.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private Map<String, Long> comptages(Connection conn, String sql, List<Object> params) throws SQLException {
        Map<String, Long> resultat = new LinkedHashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            lier(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.put(rs.getString(1), rs.getLong(2));
                }
            }
        }
        return resultat;
    }

    private void lier(PreparedStatement ps, List<Object> params) throws SQLException {
        int i = 1;
        for (Object p : params) {
            if (p instanceof String s) {
                ps.setString(i++, s);
            } else if (p instanceof Long l) {
                ps.setLong(i++, l);
            } else if (p instanceof Integer n) {
                ps.setInt(i++, n);
            } else if (p instanceof BigDecimal d) {
                ps.setBigDecimal(i++, d);
            } else {
                throw new SQLException("Type de paramètre non géré : " + p.getClass());
            }
        }
    }
}
