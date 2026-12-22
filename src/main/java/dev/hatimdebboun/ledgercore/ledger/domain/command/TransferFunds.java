package dev.hatimdebboun.ledgercore.ledger.domain.command;

import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;
import dev.hatimdebboun.ledgercore.shared.TransferId;

import java.util.Objects;

/**
 * Entry-point command to move money between two accounts. It is not handled by
 * the Account aggregate: the application layer will orchestrate the reserve,
 * credit and complete/reject steps. The idempotency key lets duplicated
 * requests be detected and not processed twice.
 */
public record TransferFunds(String idempotencyKey, TransferId transferId,
                            AccountId sourceAccountId, AccountId destinationAccountId,
                            Money amount) {

    public TransferFunds {
        Objects.requireNonNull(idempotencyKey, "idempotencyKey must not be null");
        Objects.requireNonNull(transferId, "transferId must not be null");
        Objects.requireNonNull(sourceAccountId, "sourceAccountId must not be null");
        Objects.requireNonNull(destinationAccountId, "destinationAccountId must not be null");
        Objects.requireNonNull(amount, "amount must not be null");

        if (idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("idempotencyKey must not be blank");
        }
        if (sourceAccountId.equals(destinationAccountId)) {
            throw new IllegalArgumentException("Source and destination accounts must differ");
        }
        if (!amount.isPositive()) {
            throw new IllegalArgumentException("Amount must be positive");
        }
    }
}
