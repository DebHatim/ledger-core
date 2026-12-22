package dev.hatimdebboun.ledgercore.ledger.domain.event;

import dev.hatimdebboun.ledgercore.shared.AccountId;

import java.time.Instant;
import java.util.Currency;
import java.util.Objects;

public record AccountOpened(AccountId accountId, Currency currency, Instant occurredAt)
        implements AccountEvent {

    public AccountOpened {
        Objects.requireNonNull(accountId, "accountId must not be null");
        Objects.requireNonNull(currency, "currency must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }
}
