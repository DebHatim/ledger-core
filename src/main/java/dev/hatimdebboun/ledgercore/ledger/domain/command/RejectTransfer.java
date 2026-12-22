package dev.hatimdebboun.ledgercore.ledger.domain.command;

import dev.hatimdebboun.ledgercore.ledger.domain.RejectionReason;
import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.TransferId;

import java.util.Objects;

public record RejectTransfer(AccountId accountId, TransferId transferId, RejectionReason reason) {

    public RejectTransfer {
        Objects.requireNonNull(accountId, "accountId must not be null");
        Objects.requireNonNull(transferId, "transferId must not be null");
        Objects.requireNonNull(reason, "reason must not be null");
    }
}
