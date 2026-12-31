package dev.hatimdebboun.ledgercore.ledger.infrastructure.eventstore;

import dev.hatimdebboun.ledgercore.fraudcheck.application.RecentTransferActivity;
import dev.hatimdebboun.ledgercore.shared.AccountId;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Answers the fraudcheck port with the ledgers own event store, a transfer starts
 * when the source account reserves funds.
 */
@Component
class RecentTransferActivityAdapter implements RecentTransferActivity {

    private final EventRecordRepository repository;

    RecentTransferActivityAdapter(EventRecordRepository repository) {
        this.repository = repository;
    }

    @Override
    public int countTransfersSince(AccountId accountId, Instant since) {
        return Math.toIntExact(repository.countReservationsSince(accountId.value(), since));
    }
}
