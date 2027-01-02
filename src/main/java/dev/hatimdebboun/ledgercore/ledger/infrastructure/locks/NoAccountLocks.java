package dev.hatimdebboun.ledgercore.ledger.infrastructure.locks;

import dev.hatimdebboun.ledgercore.ledger.application.AccountLocks;
import dev.hatimdebboun.ledgercore.shared.AccountId;

import java.util.Collection;
import java.util.function.Supplier;

/** {@link AccountLocks} that does not lock anything. Used when {@code ledger.locks.enabled=false}. */
class NoAccountLocks implements AccountLocks {

    @Override
    public <T> T withLocks(Collection<AccountId> accounts, Supplier<T> work) {
        return work.get();
    }
}
