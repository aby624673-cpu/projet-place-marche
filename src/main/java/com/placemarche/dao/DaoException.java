package com.placemarche.dao;

// Enveloppe les erreurs SQL pour que les couches supérieures ne connaissent pas JDBC
public class DaoException extends RuntimeException {
    public DaoException(String message, Throwable cause) {
        super(message, cause);
    }
}
