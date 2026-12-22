package dev.hatimdebboun.ledgercore.ledger.domain.event;

import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;
import dev.hatimdebboun.ledgercore.shared.TransferId;

import java.time.Instant;
import java.util.Objects;

/** The destination account received funds from an incoming transfer. */
public record FundsCredited(AccountId accountId, TransferId transferId, Money amount,
                           Instant occurredAt) implements AccountEvent {

    public FundsCredited {
        Objects.requireNonNull(accountId, "accountId must not be null");
        Objects.requireNonNull(transferId, "transferId must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }
}
