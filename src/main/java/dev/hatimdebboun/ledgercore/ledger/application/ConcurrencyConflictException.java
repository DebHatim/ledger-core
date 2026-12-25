package dev.hatimdebboun.ledgercore.ledger.application;

/** Thrown when someone else already persisted a newer version of the same account. */
public class ConcurrencyConflictException extends RuntimeException {

    public ConcurrencyConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
