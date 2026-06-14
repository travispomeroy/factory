package dev.forgelight.core.state;

/**
 * Unchecked wrapper for failures from the SQLite execution-state store, so callers
 * are not forced to handle JDBC's checked {@link java.sql.SQLException} at every seam.
 */
public class StateStoreException extends RuntimeException {

    public StateStoreException(String message, Throwable cause) {
        super(message, cause);
    }
}
