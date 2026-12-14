package dev.hatimdebboun.ledgercore.ledger.domain;

/** Thrown when an operation would break an account invariant. */
public class InvalidAccountOperationException extends RuntimeException {

    public InvalidAccountOperationException(String message) {
        super(message);
    }
}
