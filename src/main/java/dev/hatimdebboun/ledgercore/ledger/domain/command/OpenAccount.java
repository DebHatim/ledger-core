package dev.hatimdebboun.ledgercore.ledger.domain.command;

import dev.hatimdebboun.ledgercore.shared.AccountId;

import java.util.Currency;
import java.util.Objects;

public record OpenAccount(AccountId accountId, Currency currency) {

    public OpenAccount {
        Objects.requireNonNull(accountId, "accountId must not be null");
        Objects.requireNonNull(currency, "currency must not be null");
    }
}
