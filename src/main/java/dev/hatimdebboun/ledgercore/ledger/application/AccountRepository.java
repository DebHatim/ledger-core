package dev.hatimdebboun.ledgercore.ledger.application;

import dev.hatimdebboun.ledgercore.ledger.domain.Account;
import dev.hatimdebboun.ledgercore.ledger.domain.Clock;
import dev.hatimdebboun.ledgercore.ledger.domain.event.AccountEvent;
import dev.hatimdebboun.ledgercore.shared.AccountId;

import java.util.List;
import java.util.Optional;

/**
 * Loads and saves {@link Account} aggregates through the {@link EventStore} port.
 * Plain Java on purpose: Spring wiring is done in the infrastructure layer.
 */
public class AccountRepository {

    private final EventStore eventStore;
    private final Clock clock;

    public AccountRepository(EventStore eventStore, Clock clock) {
        this.eventStore = eventStore;
        this.clock = clock;
    }

    /** Rebuilds an account by replaying its events, or empty if it does not exist. */
    public Optional<Account> find(AccountId accountId) {
        List<AccountEvent> history = eventStore.load(accountId);
        if (history.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(Account.rehydrate(history, clock));
    }

    /**
     * Persists the events recorded since the account was loaded.
     *
     * @throws ConcurrencyConflictException if the account changed in the meantime
     */
    public void save(Account account) {
        // Copy first: markEventsCommitted() clears the aggregate's own list
        List<AccountEvent> newEvents = List.copyOf(account.uncommittedEvents());
        if (newEvents.isEmpty()) {
            return;
        }
        eventStore.append(account.id(), account.committedVersion(), newEvents);
        account.markEventsCommitted();
    }
}
