package dev.hatimdebboun.ledgercore.ledger.application;

import dev.hatimdebboun.ledgercore.shared.AccountId;

import java.util.Collection;
import java.util.function.Supplier;

/**
 * Port to serialize the operations that touch the same accounts, locks only reduce conflicts between
 * concurrent operations.
 */
public interface AccountLocks {

    /**
     * Runs {@code work} while holding the locks of all the given accounts, the
     * implementation must take them in a consistent order to avoid deadlocks.
     */
    <T> T withLocks(Collection<AccountId> accounts, Supplier<T> work);
}
