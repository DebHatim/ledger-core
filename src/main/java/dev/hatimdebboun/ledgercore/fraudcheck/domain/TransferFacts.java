package dev.hatimdebboun.ledgercore.fraudcheck.domain;

import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;

import java.util.Objects;

/**
 * Everything the rules need to know about a transfer. The bounded context that
 * owns the data provides {@code recentTransferCount}, so the rules stay pure.
 */
public record TransferFacts(AccountId source, AccountId destination, Money amount,
                            int recentTransferCount) {

    public TransferFacts {
        Objects.requireNonNull(source, "source must not be null");
        Objects.requireNonNull(destination, "destination must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        if (recentTransferCount < 0) {
            throw new IllegalArgumentException("recentTransferCount must not be negative");
        }
    }
}
