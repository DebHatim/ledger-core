package dev.hatimdebboun.ledgercore.fraudcheck.application;

import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;

import java.time.Instant;
import java.util.Objects;

/** A transfer to be checked. {@code requestedAt} is provided by the caller, so no clock is needed here. */
public record FraudCheckRequest(AccountId source, AccountId destination, Money amount,
                                Instant requestedAt) {

    public FraudCheckRequest {
        Objects.requireNonNull(source, "source must not be null");
        Objects.requireNonNull(destination, "destination must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(requestedAt, "requestedAt must not be null");
    }
}
