package dev.hatimdebboun.ledgercore.ledger.application;

import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;

import java.time.Instant;

/** Port: asks the fraud rules whether a transfer may go ahead. */
public interface FraudScreening {

    boolean isAllowed(AccountId source, AccountId destination, Money amount, Instant at);
}
