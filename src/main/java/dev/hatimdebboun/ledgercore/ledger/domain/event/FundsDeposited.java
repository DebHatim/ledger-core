package dev.hatimdebboun.ledgercore.ledger.domain.event;

import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;

import java.time.Instant;
import java.util.Objects;

public record FundsDeposited(AccountId accountId, Money amount, Instant occurredAt)
        implements AccountEvent {

    public FundsDeposited {
        Objects.requireNonNull(accountId, "accountId must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

}
