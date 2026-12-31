package dev.hatimdebboun.ledgercore.ledger.application;

import dev.hatimdebboun.ledgercore.ledger.domain.Account;
import dev.hatimdebboun.ledgercore.ledger.domain.Clock;
import dev.hatimdebboun.ledgercore.ledger.domain.command.OpenAccount;

/** Use case: open a new account. */
public class OpenAccountHandler {

    private final AccountRepository accounts;
    private final Clock clock;

    public OpenAccountHandler(AccountRepository accounts, Clock clock) {
        this.accounts = accounts;
        this.clock = clock;
    }

    /**
     * Opening an id that already exists fails with {@link ConcurrencyConflictException},
     * because its first event version is already taken.
     */
    public void handle(OpenAccount command) {
        accounts.save(Account.open(command, clock));
    }
}
