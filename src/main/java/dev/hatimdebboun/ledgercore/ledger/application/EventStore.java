package dev.hatimdebboun.ledgercore.ledger.application;

import dev.hatimdebboun.ledgercore.ledger.domain.event.AccountEvent;
import dev.hatimdebboun.ledgercore.shared.AccountId;

import java.util.List;

/** Port to persist and read the events of an account. */
public interface EventStore {

    /**
     * Appends events after {@code expectedVersion}, the number of events the caller
     * believes are already persisted for the account.
     *
     * @throws ConcurrencyConflictException if another writer got there first
     */
    void append(AccountId accountId, int expectedVersion, List<AccountEvent> events);

    /** Returns all events of the account in order and returns empty list if it has none. */
    List<AccountEvent> load(AccountId accountId);
}
