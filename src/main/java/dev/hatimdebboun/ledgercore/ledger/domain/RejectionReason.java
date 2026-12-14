package dev.hatimdebboun.ledgercore.ledger.domain;

/** Why a transfer was rejected. */
public enum RejectionReason {
    INSUFFICIENT_FUNDS,
    FRAUD_SUSPECTED,
    CREDIT_FAILED
}
