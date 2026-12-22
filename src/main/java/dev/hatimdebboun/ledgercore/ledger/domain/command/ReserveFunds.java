package dev.hatimdebboun.ledgercore.ledger.domain.command;

import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;
import dev.hatimdebboun.ledgercore.shared.TransferId;

import java.util.Objects;

public record ReserveFunds(AccountId accountId, TransferId transferId, Money amount) {

    public ReserveFunds {
        Objects.requireNonNull(accountId, "accountId must not be null");
        Objects.requireNonNull(transferId, "transferId must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
    }
}
