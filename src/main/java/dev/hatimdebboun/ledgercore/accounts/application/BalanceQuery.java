package dev.hatimdebboun.ledgercore.accounts.application;

import dev.hatimdebboun.ledgercore.accounts.domain.AccountBalance;
import dev.hatimdebboun.ledgercore.shared.AccountId;

import java.util.Optional;

/** Reads balances from the read model and gets eventually consistent with the ledger. */
public class BalanceQuery {

    private final AccountBalanceRepository balances;

    public BalanceQuery(AccountBalanceRepository balances) {
        this.balances = balances;
    }

    public Optional<AccountBalance> balanceOf(AccountId accountId) {
        return balances.find(accountId);
    }
}
