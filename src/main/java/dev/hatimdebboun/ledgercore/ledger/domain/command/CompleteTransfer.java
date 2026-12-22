package dev.hatimdebboun.ledgercore.ledger.domain.command;

import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.TransferId;

import java.util.Objects;

public record CompleteTransfer(AccountId accountId, TransferId transferId) {

    public CompleteTransfer {
        Objects.requireNonNull(accountId, "accountId must not be null");
        Objects.requireNonNull(transferId, "transferId must not be null");
    }
}
