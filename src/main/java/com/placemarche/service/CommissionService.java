package com.placemarche.service;

import com.placemarche.dao.CommissionDao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;

public class CommissionService {

    public static final BigDecimal TAUX_PAR_DEFAUT_SECOURS = new BigDecimal("0.10");

    private final CommissionDao commissionDao;

    public CommissionService(CommissionDao commissionDao) {
        this.commissionDao = commissionDao;
    }

    // RG-08, par ordre de priorité : taux du vendeur, taux de la catégorie, taux par défaut (10 %)
    public BigDecimal tauxApplicable(Connection conn, long offreId) throws SQLException {
        CommissionDao.TauxDisponibles taux = commissionDao.lireTaux(conn, offreId);
        if (taux.boutique() != null) {
            return taux.boutique();
        }
        if (taux.categorie() != null) {
            return taux.categorie();
        }
        if (taux.parDefaut() != null) {
            return taux.parDefaut();
        }
        return TAUX_PAR_DEFAUT_SECOURS;
    }
}
