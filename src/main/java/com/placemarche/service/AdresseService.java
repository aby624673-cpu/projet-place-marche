package com.placemarche.service;

import com.placemarche.dao.AdresseDao;
import com.placemarche.modele.Adresse;
import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public class AdresseService {

    private static final int ERREUR_CLE_ETRANGERE_MYSQL = 1451;

    private final AdresseDao adresseDao;

    public AdresseService(AdresseDao adresseDao) {
        this.adresseDao = adresseDao;
    }

    // EF-04 : plusieurs adresses, une seule par défaut
    public Adresse ajouter(Utilisateur acteur, String libelle, String rue, String ville,
                           String region, String pays, String telephone, boolean parDefaut) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        String libelleValide = Validation.texteObligatoire(libelle, "libellé", 60);
        String rueValide = Validation.texteObligatoire(rue, "rue", 200);
        String villeValide = Validation.texteObligatoire(ville, "ville", 100);
        String regionValide = Validation.texteFacultatif(region, "région", 100);
        String paysValide = Validation.texteObligatoire(pays, "pays", 100);
        String telephoneValide = Validation.telephoneFacultatif(telephone, "téléphone");

        return Transactions.executer(conn -> {
            List<Adresse> existantes = adresseDao.trouverParUtilisateur(conn, acteur.getId());
            // La première adresse devient automatiquement l'adresse par défaut
            boolean defaut = parDefaut || existantes.isEmpty();
            if (defaut) {
                adresseDao.retirerParDefaut(conn, acteur.getId());
            }
            Adresse nouvelle = new Adresse(acteur.getId(), libelleValide, rueValide, villeValide,
                    regionValide, paysValide, defaut);
            nouvelle.setTelephone(telephoneValide);
            return adresseDao.creer(conn, nouvelle);
        });
    }

    public List<Adresse> lister(Utilisateur acteur) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        return Transactions.executer(conn -> adresseDao.trouverParUtilisateur(conn, acteur.getId()));
    }

    public void definirParDefaut(Utilisateur acteur, long adresseId) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        Transactions.executer(conn -> {
            chargerAdressePropre(conn, acteur, adresseId);
            adresseDao.retirerParDefaut(conn, acteur.getId());
            adresseDao.definirParDefaut(conn, adresseId);
            return null;
        });
    }

    public void supprimer(Utilisateur acteur, long adresseId) {
        Autorisation.exigerRole(acteur, Role.CLIENT, Role.VENDEUR);
        Transactions.executer(conn -> {
            chargerAdressePropre(conn, acteur, adresseId);
            try {
                adresseDao.supprimer(conn, adresseId);
            } catch (SQLException e) {
                // Une commande référence cette adresse : on ne peut pas la supprimer
                if (e.getErrorCode() == ERREUR_CLE_ETRANGERE_MYSQL) {
                    throw new ValidationException(
                            "Cette adresse est utilisée par une commande et ne peut pas être supprimée.");
                }
                throw e;
            }
            return null;
        });
    }

    // RG-15 : un utilisateur n'accède qu'à ses propres adresses
    private Adresse chargerAdressePropre(Connection conn, Utilisateur acteur, long adresseId)
            throws SQLException {
        return adresseDao.trouverParId(conn, adresseId)
                .filter(a -> a.getUtilisateurId() == acteur.getId())
                .orElseThrow(() -> new ValidationException("Adresse introuvable."));
    }
}