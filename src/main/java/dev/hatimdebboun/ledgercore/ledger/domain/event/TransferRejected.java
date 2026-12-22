package dev.hatimdebboun.ledgercore.ledger.domain.event;

import dev.hatimdebboun.ledgercore.ledger.domain.RejectionReason;
import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;
import dev.hatimdebboun.ledgercore.shared.TransferId;

import java.time.Instant;
import java.util.Objects;

/**
 * A transfer was rejected. {@code releasedAmount} is the reservation given back
 * to the available balance, or zero if nothing had been reserved.
 */
public record TransferRejected (AccountId accountId, TransferId transferId, Money releasedAmount,
                               RejectionReason rejectionReason, Instant occurredAt) implements AccountEvent {

    public TransferRejected {
        Objects.requireNonNull(accountId, "accountId must not be null");
        Objects.requireNonNull(transferId, "transferId must not be null");
        Objects.requireNonNull(releasedAmount, "releasedAmount must not be null");
        Objects.requireNonNull(rejectionReason, "reason must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }
}
