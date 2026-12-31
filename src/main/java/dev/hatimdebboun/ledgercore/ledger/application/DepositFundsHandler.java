package dev.hatimdebboun.ledgercore.ledger.application;

import dev.hatimdebboun.ledgercore.ledger.domain.Account;
import dev.hatimdebboun.ledgercore.ledger.domain.command.DepositFunds;

/** Use case: deposit funds into an account. */
public class DepositFundsHandler {

    private final AccountRepository accounts;

    public DepositFundsHandler(AccountRepository accounts) {
        this.accounts = accounts;
    }

    public void handle(DepositFunds command) {
        Account account = accounts.find(command.accountId())
                .orElseThrow(() -> new AccountNotFoundException(command.accountId()));
        account.deposit(command);
        accounts.save(account);
    }
}
