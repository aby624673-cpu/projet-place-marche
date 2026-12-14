package com.placemarche.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;

public interface CommissionDao {

    // Les trois taux possibles (RG-08). Un taux null signifie « non défini ».
    record TauxDisponibles(BigDecimal boutique, BigDecimal categorie, BigDecimal parDefaut) {
    }

    TauxDisponibles lireTaux(Connection conn, long offreId) throws SQLException;
}
