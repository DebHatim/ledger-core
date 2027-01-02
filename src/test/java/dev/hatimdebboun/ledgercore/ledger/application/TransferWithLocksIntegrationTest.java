package dev.hatimdebboun.ledgercore.ledger.application;

import dev.hatimdebboun.ledgercore.ledger.domain.command.DepositFunds;
import dev.hatimdebboun.ledgercore.ledger.domain.command.OpenAccount;
import dev.hatimdebboun.ledgercore.ledger.domain.command.TransferFunds;
import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;
import dev.hatimdebboun.ledgercore.shared.TransferId;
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

import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * With the account locks on, concurrent transfers between the same accounts queue up
 * instead of colliding, so all of them complete.
 */
@Testcontainers
@SpringBootTest(properties = {
        "ledger.outbox.publisher.enabled=false",
        "spring.kafka.admin.auto-create=false",
        "spring.kafka.listener.auto-startup=false",
        "fraudcheck.velocity-max-transfers=1000",
        "ledger.locks.wait-timeout-ms=10000"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class TransferWithLocksIntegrationTest {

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

    @Test
    void twentyConcurrentTransfersBetweenTheSameAccountsAllComplete() throws Exception {
        AccountId a = newAccount("200.00");
        AccountId b = newAccount("200.00");
        ExecutorService executor = Executors.newFixedThreadPool(10);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<TransferResult>> results = new ArrayList<>();

        for (int i = 0; i < 10; i++) {
            results.add(executor.submit(() -> {
                start.await();
                return transfer(a, b, "1.00");
            }));
            results.add(executor.submit(() -> {
                start.await();
                return transfer(b, a, "2.00");
            }));
        }
        start.countDown();

        // get() rethrows any failure so no transfer may run out of retries
        for (Future<TransferResult> result : results) {
            assertThat(result.get().status()).isEqualTo(TransferResult.Status.COMPLETED);
        }
        executor.shutdown();

        // a: 200 - 10 x 1.00 + 10 x 2.00
        // b: 200 + 10 x 1.00 - 10 x 2.00
        assertThat(available(a)).isEqualTo(eur("210.00"));
        assertThat(available(b)).isEqualTo(eur("190.00"));
        assertThat(reserved(a)).isEqualTo(eur("0.00"));
        assertThat(reserved(b)).isEqualTo(eur("0.00"));
        assertThat(available(a).add(available(b))).isEqualTo(eur("400.00"));
    }

    private AccountId newAccount(String initialBalance) {
        AccountId id = AccountId.newId();
        openAccount.handle(new OpenAccount(id, EUR));
        depositFunds.handle(new DepositFunds(id, eur(initialBalance)));
        return id;
    }

    private TransferResult transfer(AccountId from, AccountId to, String amount) {
        return transferFunds.handle(new TransferFunds("key-" + UUID.randomUUID(),
                TransferId.newId(), from, to, eur(amount)));
    }

    private Money available(AccountId id) {
        return accounts.find(id).orElseThrow().availableBalance();
    }

    private Money reserved(AccountId id) {
        return accounts.find(id).orElseThrow().reservedBalance();
    }

    private static Money eur(String amount) {
        return Money.of(amount, "EUR");
    }
}
