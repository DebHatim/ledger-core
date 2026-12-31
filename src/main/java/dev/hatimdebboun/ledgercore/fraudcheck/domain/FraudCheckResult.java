package dev.hatimdebboun.ledgercore.fraudcheck.domain;

import java.util.Objects;

/** Outcome of evaluating a transfer against the fraud rules. */
public record FraudCheckResult(boolean approved, String reason) {

    public static FraudCheckResult approve() {
        return new FraudCheckResult(true, null);
    }

    public static FraudCheckResult reject(String reason) {
        return new FraudCheckResult(false, Objects.requireNonNull(reason, "reason must not be null"));
    }
}
