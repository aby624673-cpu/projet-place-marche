package com.placemarche.service;

import com.placemarche.dao.CategorieDao;
import com.placemarche.modele.Categorie;
import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public class CategorieService {

    private static final int ERREUR_CLE_ETRANGERE_MYSQL = 1451;

    private final CategorieDao categorieDao;

    public CategorieService(CategorieDao categorieDao) {
        this.categorieDao = categorieDao;
    }

    // EF-05 : arbre de catégories géré par l'administrateur. parentId = null : catégorie racine.
    public Categorie creer(Utilisateur acteur, Long parentId, String nom, BigDecimal tauxCommission) {
        Autorisation.exigerRole(acteur, Role.ADMIN);
        String nomValide = Validation.texteObligatoire(nom, "nom", 100);
        BigDecimal tauxValide = validerTaux(tauxCommission);

        return Transactions.executer(conn -> {
            if (parentId != null) {
                charger(conn, parentId, "La catégorie parente est introuvable.");
            }
            return categorieDao.creer(conn, new Categorie(parentId, nomValide, tauxValide));
        });
    }

    public Categorie modifier(Utilisateur acteur, long id, String nom, BigDecimal tauxCommission) {
        Autorisation.exigerRole(acteur, Role.ADMIN);
        String nomValide = Validation.texteObligatoire(nom, "nom", 100);
        BigDecimal tauxValide = validerTaux(tauxCommission);

        return Transactions.executer(conn -> {
            Categorie categorie = charger(conn, id, "Catégorie introuvable.");
            categorie.setNom(nomValide);
            categorie.setTauxCommission(tauxValide);
            categorieDao.modifier(conn, categorie);
            return categorie;
        });
    }

    /** Modifie le nom, le taux et la catégorie parente (déplacement dans l'arbre, sans créer de boucle). */
    public Categorie modifier(Utilisateur acteur, long id, Long parentId, String nom, BigDecimal tauxCommission) {
        Autorisation.exigerRole(acteur, Role.ADMIN);
        String nomValide = Validation.texteObligatoire(nom, "nom", 100);
        BigDecimal tauxValide = validerTaux(tauxCommission);

        return Transactions.executer(conn -> {
            Categorie categorie = charger(conn, id, "Catégorie introuvable.");
            if (parentId != null) {
                if (parentId == id) {
                    throw new ValidationException("parent", "Une catégorie ne peut pas être sa propre parente.");
                }
                // on remonte l'arbre depuis le nouveau parent : on ne doit jamais retomber sur la catégorie déplacée
                Long courant = parentId;
                for (int i = 0; courant != null && i < 100; i++) {
                    if (courant == id) {
                        throw new ValidationException("parent",
                                "Impossible : la catégorie parente choisie est une sous-catégorie de celle-ci.");
                    }
                    final Long visite = courant;
                    courant = charger(conn, visite, "La catégorie parente est introuvable.").getParentId();
                }
            }
            categorie.setNom(nomValide);
            categorie.setTauxCommission(tauxValide);
            categorie.setParentId(parentId);
            categorieDao.modifier(conn, categorie);
            return categorie;
        });
    }

    public void supprimer(Utilisateur acteur, long id) {
        Autorisation.exigerRole(acteur, Role.ADMIN);
        Transactions.executer(conn -> {
            charger(conn, id, "Catégorie introuvable.");
            try {
                categorieDao.supprimer(conn, id);
            } catch (SQLException e) {
                if (e.getErrorCode() == ERREUR_CLE_ETRANGERE_MYSQL) {
                    throw new ValidationException(
                            "Cette catégorie contient des sous-catégories ou des produits : suppression impossible.");
                }
                throw e;
            }
            return null;
        });
    }

    // Lecture publique : le visiteur parcourt le catalogue sans compte
    public List<Categorie> toutes() {
        return Transactions.executer(categorieDao::trouverToutes);
    }

    public List<Categorie> enfants(Long parentId) {
        return Transactions.executer(conn -> categorieDao.trouverEnfants(conn, parentId));
    }

    // Le taux est une fraction : 0.08 = 8 %. Null = pas de taux propre (RG-08).
    private BigDecimal validerTaux(BigDecimal taux) {
        if (taux == null) {
            return null;
        }
        if (taux.signum() < 0 || taux.compareTo(BigDecimal.ONE) > 0) {
            throw new ValidationException("taux de commission",
                    "Le taux de commission doit être compris entre 0 % et 100 %.");
        }
        if (taux.stripTrailingZeros().scale() > 4) {
            throw new ValidationException("taux de commission",
                    "Le taux de commission accepte au maximum 2 décimales en pourcentage.");
        }
        return taux;
    }

    private Categorie charger(Connection conn, long id, String messageIntrouvable) throws SQLException {
        return categorieDao.trouverParId(conn, id)
                .orElseThrow(() -> new ValidationException(messageIntrouvable));
    }
}