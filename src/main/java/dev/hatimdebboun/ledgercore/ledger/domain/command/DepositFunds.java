package dev.hatimdebboun.ledgercore.ledger.domain.command;

import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;

import java.util.Objects;

public record DepositFunds(AccountId accountId, Money amount) {

    public DepositFunds {
        Objects.requireNonNull(accountId, "accountId must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
    }
}
