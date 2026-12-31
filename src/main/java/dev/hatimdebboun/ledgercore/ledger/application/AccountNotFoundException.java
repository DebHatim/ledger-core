package dev.hatimdebboun.ledgercore.ledger.application;

import dev.hatimdebboun.ledgercore.shared.AccountId;

/** Thrown when an operation refers to an account that does not exist. */
public class AccountNotFoundException extends RuntimeException {

    public AccountNotFoundException(AccountId accountId) {
        super("Account " + accountId + " does not exist");
    }
}
