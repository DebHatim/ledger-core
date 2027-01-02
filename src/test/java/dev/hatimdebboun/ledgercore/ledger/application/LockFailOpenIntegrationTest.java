package dev.hatimdebboun.ledgercore.ledger.application;

import dev.hatimdebboun.ledgercore.ledger.domain.command.DepositFunds;
import dev.hatimdebboun.ledgercore.ledger.domain.command.OpenAccount;
import dev.hatimdebboun.ledgercore.ledger.domain.command.TransferFunds;
import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;
import dev.hatimdebboun.ledgercore.shared.TransferId;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.Currency;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The locks are only an optimization because with Redis stopped, transfers must still complete
 * without lock and the circuit breaker must end up open.
 */
@Testcontainers
@SpringBootTest(properties = {
        "ledger.outbox.publisher.enabled=false",
        "spring.kafka.admin.auto-create=false",
        "spring.kafka.listener.auto-startup=false",
        "fraudcheck.velocity-max-transfers=1000"
})
// Closes the Spring context and the Redis client right after this class
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class LockFailOpenIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16");

    @Container
    static GenericContainer<?> redis = new GenericContainer<>("redis:7").withExposedPorts(6379);

    @DynamicPropertySource
    static void redisProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    }

    private static final Currency EUR = Currency.getInstance("EUR");

    @Autowired
    private OpenAccountHandler openAccount;

    @Autowired
    private DepositFundsHandler depositFunds;

    @Autowired
    private TransferFundsHandler transferFunds;

    @Autowired
    private AccountRepository accounts;

    @Autowired
    private CircuitBreaker redisLocksCircuitBreaker;

    @Test
    void transfersStillCompleteWhenRedisIsDown() {
        AccountId a = newAccount("100.00");
        AccountId b = newAccount("0.00");
        // With Redis up, the circuit breaker is closed and the transfer takes the locks
        assertThat(transfer(a, b, "1.00").status()).isEqualTo(TransferResult.Status.COMPLETED);
        assertThat(redisLocksCircuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);

        redis.stop();

        // Redis is inactive so every transfer must go ahead without lock
        for (int i = 0; i < 5; i++) {
            assertThat(transfer(a, b, "1.00").status()).isEqualTo(TransferResult.Status.COMPLETED);
        }

        // After a few failures the breaker stops trying, so transfers do not pay the timeout
        assertThat(redisLocksCircuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        // Six transfers of 1 in total and no money created or lost
        assertThat(accounts.find(a).orElseThrow().availableBalance()).isEqualTo(eur("94.00"));
        assertThat(accounts.find(b).orElseThrow().availableBalance()).isEqualTo(eur("6.00"));
    }

    private AccountId newAccount(String initialBalance) {
        AccountId id = AccountId.newId();
        openAccount.handle(new OpenAccount(id, EUR));
        if (!"0.00".equals(initialBalance)) {
            depositFunds.handle(new DepositFunds(id, eur(initialBalance)));
        }
        return id;
    }

    private TransferResult transfer(AccountId from, AccountId to, String amount) {
        return transferFunds.handle(new TransferFunds("key-" + UUID.randomUUID(),
                TransferId.newId(), from, to, eur(amount)));
    }

    private static Money eur(String amount) {
        return Money.of(amount, "EUR");
    }
}
