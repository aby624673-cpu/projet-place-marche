package com.placemarche.modele;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Critères combinables de la recherche à facettes (EF-09 à EF-12). */
public class CritereRecherche {

    private String texte;
    private Long categorieId;
    private List<Long> categorieIds = new ArrayList<>();     // catégorie + descendants, rempli par le service
    private BigDecimal prixMin;
    private BigDecimal prixMax;
    private Long boutiqueId;
    private Set<String> marques = new LinkedHashSet<>();
    private Set<String> boutiqueNoms = new LinkedHashSet<>();
    private Map<String, Set<String>> attributs = new LinkedHashMap<>();
    private boolean disponibleSeulement;
    private Integer noteMin;
    private Tri tri = Tri.PERTINENCE;
    private int page = 1;
    private int taille = 20;
    private Long apresId;        // pagination par curseur (keyset), tri NOUVEAUTE uniquement

    public String getTexte() { return texte; }
    public CritereRecherche texte(String texte) { this.texte = texte; return this; }

    public Long getCategorieId() { return categorieId; }
    public CritereRecherche categorie(Long id) { this.categorieId = id; return this; }

    public List<Long> getCategorieIds() { return categorieIds; }
    public void setCategorieIds(List<Long> ids) { this.categorieIds = ids; }

    public BigDecimal getPrixMin() { return prixMin; }
    public CritereRecherche prixMin(BigDecimal v) { this.prixMin = v; return this; }

    public BigDecimal getPrixMax() { return prixMax; }
    public CritereRecherche prixMax(BigDecimal v) { this.prixMax = v; return this; }

    public Long getBoutiqueId() { return boutiqueId; }
    public CritereRecherche boutique(Long id) { this.boutiqueId = id; return this; }

    public Set<String> getBoutiqueNoms() { return boutiqueNoms; }
    public CritereRecherche boutiqueNom(String nom) { this.boutiqueNoms.add(nom); return this; }

    public Set<String> getMarques() { return marques; }
    public CritereRecherche marque(String m) { this.marques.add(m); return this; }

    public Map<String, Set<String>> getAttributs() { return attributs; }
    public CritereRecherche attribut(String nom, String valeur) {
        this.attributs.computeIfAbsent(nom, k -> new LinkedHashSet<>()).add(valeur);
        return this;
    }

    public boolean isDisponibleSeulement() { return disponibleSeulement; }
    public CritereRecherche disponibleSeulement(boolean v) { this.disponibleSeulement = v; return this; }

    public Integer getNoteMin() { return noteMin; }
    public CritereRecherche noteMin(Integer v) { this.noteMin = v; return this; }

    public Tri getTri() { return tri; }
    public CritereRecherche tri(Tri t) { this.tri = t == null ? Tri.PERTINENCE : t; return this; }

    public int getPage() { return page; }
    public CritereRecherche page(int p) { this.page = p; return this; }

    public int getTaille() { return taille; }
    public CritereRecherche taille(int t) { this.taille = t; return this; }

    public Long getApresId() { return apresId; }
    public CritereRecherche apresId(Long id) { this.apresId = id; return this; }

    /** Clé de cache des comptages de facettes : tout sauf le tri et la pagination. */
    public String cleFacettes() {
        return texte + "|" + categorieId + "|" + prixMin + "|" + prixMax + "|" + boutiqueId + "|" + boutiqueNoms + "|" + marques + "|"
                + attributs + "|" + disponibleSeulement + "|" + noteMin;
    }
}
