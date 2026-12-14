package com.placemarche.service;

import com.placemarche.dao.BoutiqueDao;
import com.placemarche.dao.ParametreDao;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;

import java.math.BigDecimal;

/** « Paramétrer les commissions » (administrateur) : taux par défaut et taux propre à un vendeur (RG-08). */
public class ParametrageService {

    public static final String CLE_TAUX_DEFAUT = "taux_commission_defaut";

    private final ParametreDao parametreDao;
    private final BoutiqueDao boutiqueDao;

    public ParametrageService(ParametreDao parametreDao, BoutiqueDao boutiqueDao) {
        this.parametreDao = parametreDao;
        this.boutiqueDao = boutiqueDao;
    }

    public BigDecimal tauxParDefaut() {
        return Transactions.executer(conn -> parametreDao.lire(conn, CLE_TAUX_DEFAUT)
                .map(v -> {
                    try {
                        return new BigDecimal(v.trim());
                    } catch (NumberFormatException e) {
                        return CommissionService.TAUX_PAR_DEFAUT_SECOURS;
                    }
                }).orElse(CommissionService.TAUX_PAR_DEFAUT_SECOURS));
    }

    public BigDecimal definirTauxParDefaut(Utilisateur acteur, BigDecimal taux) {
        Autorisation.exigerRole(acteur, Role.ADMIN);
        BigDecimal valide = validerTaux(taux, true);
        Transactions.executer(conn -> {
            parametreDao.ecrire(conn, CLE_TAUX_DEFAUT, valide.toPlainString());
            return null;
        });
        return valide;
    }

    /** taux = null : le vendeur retombe sur le taux de la catégorie ou le taux par défaut. */
    public Boutique definirTauxBoutique(Utilisateur acteur, long boutiqueId, BigDecimal taux) {
        Autorisation.exigerRole(acteur, Role.ADMIN);
        BigDecimal valide = validerTaux(taux, false);
        return Transactions.executer(conn -> {
            boutiqueDao.trouverParId(conn, boutiqueId)
                    .orElseThrow(() -> new ValidationException("Boutique introuvable."));
            boutiqueDao.changerTaux(conn, boutiqueId, valide);
            return boutiqueDao.trouverParId(conn, boutiqueId).orElseThrow();
        });
    }

    private BigDecimal validerTaux(BigDecimal taux, boolean obligatoire) {
        if (taux == null) {
            if (obligatoire) {
                throw new ValidationException("taux", "Le taux de commission est obligatoire.");
            }
            return null;
        }
        if (taux.signum() < 0 || taux.compareTo(BigDecimal.ONE) > 0) {
            throw new ValidationException("taux", "Le taux de commission doit être compris entre 0 % et 100 %.");
        }
        if (taux.stripTrailingZeros().scale() > 4) {
            throw new ValidationException("taux", "Le taux accepte au maximum 2 décimales en pourcentage.");
        }
        return taux;
    }
}
