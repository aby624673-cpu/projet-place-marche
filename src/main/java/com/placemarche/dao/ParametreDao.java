package com.placemarche.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

public interface ParametreDao {
    Optional<String> lire(Connection conn, String cle) throws SQLException;
    void ecrire(Connection conn, String cle, String valeur) throws SQLException;
}
