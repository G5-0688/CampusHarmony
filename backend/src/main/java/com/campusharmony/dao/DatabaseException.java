package com.campusharmony.dao;

import java.sql.SQLException;

/** A failed write stops the transaction, even when earlier statements succeeded. */
public class DatabaseException extends RuntimeException {
    public DatabaseException(SQLException cause) {
        super("Database operation failed", cause);
    }

    public boolean isConstraintViolation() {
        SQLException cause = (SQLException) getCause();
        String state = cause.getSQLState();
        return state != null && (state.startsWith("23") || state.startsWith("22"));
    }
}
