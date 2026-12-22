package dev.hatimdebboun.ledgercore.ledger.domain.event;

import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;
import dev.hatimdebboun.ledgercore.shared.TransferId;

import java.time.Instant;
import java.util.Objects;

public record FundsReserved (AccountId accountId, TransferId transferId, Money amount,
                            Instant occurredAt) implements AccountEvent {

    public FundsReserved {
        Objects.requireNonNull(accountId, "accountId must not be null");
        Objects.requireNonNull(transferId, "transferId must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }
}
