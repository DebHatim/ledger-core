package dev.hatimdebboun.ledgercore.ledger.infrastructure.eventstore;

import dev.hatimdebboun.ledgercore.ledger.application.AccountRepository;
import dev.hatimdebboun.ledgercore.ledger.application.ConcurrencyConflictException;
import dev.hatimdebboun.ledgercore.ledger.application.EventStore;
import dev.hatimdebboun.ledgercore.ledger.domain.Account;
import dev.hatimdebboun.ledgercore.ledger.domain.Clock;
import dev.hatimdebboun.ledgercore.ledger.domain.command.DepositFunds;
import dev.hatimdebboun.ledgercore.ledger.domain.command.OpenAccount;
import dev.hatimdebboun.ledgercore.ledger.domain.command.ReserveFunds;
import dev.hatimdebboun.ledgercore.ledger.domain.event.AccountEvent;
import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;
import dev.hatimdebboun.ledgercore.shared.TransferId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Instant;
import java.util.Currency;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs the event store against a real PostgreSQL started by Testcontainers.
 * Kafka is not needed here, so the outbox publisher and topic creation are switched off.
 */
@SpringBootTest(properties = {
        "ledger.outbox.publisher.enabled=false",
        "spring.kafka.admin.auto-create=false",
        "spring.kafka.listener.auto-startup=false"
})
@Testcontainers
class JpaEventStoreIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16");

    private static final Currency EUR = Currency.getInstance("EUR");
    private static final Clock FIXED_CLOCK = () -> Instant.parse("2026-01-15T10:00:00Z");

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private EventStore eventStore;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void savesEventsAndRebuildsTheAccountFromThem() {
        AccountId id = AccountId.newId();
        Account account = Account.open(new OpenAccount(id, EUR), FIXED_CLOCK);
        account.deposit(new DepositFunds(id, Money.of("100.00", "EUR")));
        account.reserveFunds(new ReserveFunds(id, TransferId.newId(), Money.of("30.00", "EUR")));
        List<AccountEvent> expectedEvents = List.copyOf(account.uncommittedEvents());

        accountRepository.save(account);

        // The JSON round trip must give back exactly the same events
        assertThat(eventStore.load(id)).isEqualTo(expectedEvents);
        assertThat(account.uncommittedEvents()).isEmpty();

        Account rebuilt = accountRepository.find(id).orElseThrow();
        assertThat(rebuilt.availableBalance()).isEqualTo(Money.of("70.00", "EUR"));
        assertThat(rebuilt.reservedBalance()).isEqualTo(Money.of("30.00", "EUR"));
        assertThat(rebuilt.committedVersion()).isEqualTo(3);
    }

    @Test
    void returnsEmptyForAnUnknownAccount() {
        assertThat(accountRepository.find(AccountId.newId())).isEmpty();
    }

    @Test
    void rejectsAWriteBasedOnAStaleVersion() {
        AccountId id = AccountId.newId();
        accountRepository.save(Account.open(new OpenAccount(id, EUR), FIXED_CLOCK));

        // Two writers load the same version of the account
        Account first = accountRepository.find(id).orElseThrow();
        Account second = accountRepository.find(id).orElseThrow();

        first.deposit(new DepositFunds(id, Money.of("10.00", "EUR")));
        accountRepository.save(first);

        second.deposit(new DepositFunds(id, Money.of("20.00", "EUR")));
        assertThatThrownBy(() -> accountRepository.save(second))
                .isInstanceOf(ConcurrencyConflictException.class);

        // Only the first writer's event was persisted
        assertThat(accountRepository.find(id).orElseThrow().availableBalance())
                .isEqualTo(Money.of("10.00", "EUR"));
    }

    @Test
    void eventStoreIsAppendOnly() {
        AccountId id = AccountId.newId();
        accountRepository.save(Account.open(new OpenAccount(id, EUR), FIXED_CLOCK));

        assertThatThrownBy(() ->
                jdbcTemplate.update("DELETE FROM event_store WHERE aggregate_id = ?", id.value()))
                .hasMessageContaining("append-only");
    }
}