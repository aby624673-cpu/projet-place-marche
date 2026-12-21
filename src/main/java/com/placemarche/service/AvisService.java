package com.placemarche.service;

import com.placemarche.dao.AvisDao;
import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.Avis;
import com.placemarche.modele.ContexteAvis;
import com.placemarche.modele.Role;
import com.placemarche.modele.StatutSousCommande;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;
import com.placemarche.util.CachesCatalogue;

import java.sql.SQLException;
import java.util.List;
import java.util.Set;

/** EF-28 et RG-14 : avis sur une offre reçue. */
public class AvisService {

    private static final int ERREUR_DOUBLON_MYSQL = 1062;

    private final AvisDao avisDao;

    public AvisService(AvisDao avisDao) {
        this.avisDao = avisDao;
    }

    public Avis donner(Utilisateur acteur, long ligneCommandeId, int note, String commentaire) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        if (note < 1 || note > 5) {
            throw new ValidationException("note", "La note doit être comprise entre 1 et 5.");
        }
        String texte = Validation.texteFacultatif(commentaire, "commentaire", 2000);
        Avis avis = Transactions.executer(conn -> {
            ContexteAvis contexte = avisDao.contexteLigne(conn, ligneCommandeId)
                    .orElseThrow(() -> new ValidationException("Article commandé introuvable."));
            if (contexte.clientId() != acteur.getId()) {
                throw new AccesRefuseException("Vous ne pouvez noter que vos propres achats.");
            }
            // RG-14 : uniquement une offre reçue
            if (contexte.statutSousCommande() != StatutSousCommande.LIVREE) {
                throw new ValidationException("Vous pourrez donner votre avis une fois l'article livré.");
            }
            if (avisDao.existePourLigne(conn, ligneCommandeId)) {
                throw new ValidationException("Vous avez déjà donné votre avis sur cet article.");
            }
            try {
                return avisDao.creer(conn, ligneCommandeId, acteur.getId(), contexte.offreId(), note, texte);
            } catch (SQLException e) {
                if (e.getErrorCode() == ERREUR_DOUBLON_MYSQL) {          // deux clics simultanés
                    throw new ValidationException("Vous avez déjà donné votre avis sur cet article.");
                }
                throw e;
            }
        });
        CachesCatalogue.FICHES.invaliderTout();     // la note moyenne affichée change
        CachesCatalogue.FACETTES.invaliderTout();
        return avis;
    }

    public List<Avis> avisDuProduit(long produitId, int page, int taille) {
        int limite = Validation.taillePage(taille);
        int decalage = Validation.decalage(page, taille);
        return Transactions.executer(conn -> avisDao.parProduit(conn, produitId, limite, decalage));
    }

    /** Lignes déjà notées par le client (pour griser le bouton « Donner un avis »). */
    public Set<Long> lignesDejaNotees(Utilisateur acteur) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        return Transactions.executer(conn -> avisDao.ligneIdsAvisees(conn, acteur.getId()));
    }
}
