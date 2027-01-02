package dev.hatimdebboun.ledgercore.ledger.application;

import dev.hatimdebboun.ledgercore.ledger.domain.Account;
import dev.hatimdebboun.ledgercore.ledger.domain.InvalidAccountOperationException;
import dev.hatimdebboun.ledgercore.ledger.domain.RejectionReason;
import dev.hatimdebboun.ledgercore.ledger.domain.command.DepositFunds;
import dev.hatimdebboun.ledgercore.ledger.domain.command.OpenAccount;
import dev.hatimdebboun.ledgercore.ledger.domain.command.TransferFunds;
import dev.hatimdebboun.ledgercore.ledger.domain.event.AccountEvent;
import dev.hatimdebboun.ledgercore.ledger.domain.event.FundsReserved;
import dev.hatimdebboun.ledgercore.ledger.domain.event.TransferRejected;
import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;
import dev.hatimdebboun.ledgercore.shared.TransferId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs the transfer use case against a real PostgreSQL. Kafka is not needed, so the outbox
 * publisher and topic creation are switched off. The velocity limit is lowered to 3.
 */
@SpringBootTest(properties = {
        "ledger.outbox.publisher.enabled=false",
        "spring.kafka.admin.auto-create=false",
        "spring.kafka.listener.auto-startup=false",
        "ledger.locks.enabled=false",
        "fraudcheck.velocity-max-transfers=3"
})
@Testcontainers
class TransferFundsIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16");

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
    private EventStore eventStore;

    @Test
    void aTransferMovesFundsAndKeepsTheTotalMoneyConstant() {
        AccountId a = newAccount("100.00");
        AccountId b = newAccount(null);
        Money totalBefore = totalMoney(a, b);

        TransferResult result = transfer(a, b, "40.00");

        assertThat(result.status()).isEqualTo(TransferResult.Status.COMPLETED);
        assertThat(available(a)).isEqualTo(eur("60.00"));
        assertThat(available(b)).isEqualTo(eur("40.00"));
        assertThat(reserved(a)).isEqualTo(eur("0.00"));
        // The invariant: money is neither created nor destroyed
        assertThat(totalMoney(a, b)).isEqualTo(totalBefore);
    }

    @Test
    void rejectsATransferWithInsufficientFunds() {
        AccountId a = newAccount("10.00");
        AccountId b = newAccount(null);

        TransferResult result = transfer(a, b, "40.00");

        assertThat(result.status()).isEqualTo(TransferResult.Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RejectionReason.INSUFFICIENT_FUNDS);
        assertThat(available(a)).isEqualTo(eur("10.00"));
        assertThat(available(b)).isEqualTo(eur("0.00"));
    }

    @Test
    void aFraudRejectionReleasesTheReservationAndLeavesAnAuditTrail() {
        AccountId a = newAccount("5000.00");
        AccountId b = newAccount(null);

        // 1500.00 is above the default per-transaction limit of 1000.00
        TransferResult result = transfer(a, b, "1500.00");

        assertThat(result.status()).isEqualTo(TransferResult.Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RejectionReason.FRAUD_SUSPECTED);
        assertThat(available(a)).isEqualTo(eur("5000.00"));
        assertThat(reserved(a)).isEqualTo(eur("0.00"));

        // AccountOpened, FundsDeposited, FundsReserved, TransferRejected
        List<AccountEvent> events = eventStore.load(a);
        assertThat(events).hasSize(4);
        assertThat(events.get(2)).isInstanceOf(FundsReserved.class);
        assertThat(events.get(3)).isInstanceOf(TransferRejected.class);
    }

    @Test
    void rejectsATransferToAnUnknownAccount() {
        AccountId a = newAccount("100.00");

        TransferResult result = transfer(a, AccountId.newId(), "10.00");

        assertThat(result.status()).isEqualTo(TransferResult.Status.REJECTED);
        assertThat(result.rejectionReason()).isEqualTo(RejectionReason.CREDIT_FAILED);
        assertThat(available(a)).isEqualTo(eur("100.00"));
        assertThat(reserved(a)).isEqualTo(eur("0.00"));
    }

    @Test
    void failsWhenTheSourceAccountDoesNotExist() {
        AccountId b = newAccount(null);

        assertThatThrownBy(() -> transfer(AccountId.newId(), b, "10.00"))
                .isInstanceOf(AccountNotFoundException.class);
    }

    @Test
    void theVelocityRuleRejectsTooManyTransfersInAShortPeriod() {
        AccountId a = newAccount("100.00");
        AccountId b = newAccount(null);

        for (int i = 0; i < 3; i++) {
            assertThat(transfer(a, b, "1.00").status()).isEqualTo(TransferResult.Status.COMPLETED);
        }
        TransferResult fourth = transfer(a, b, "1.00");

        assertThat(fourth.status()).isEqualTo(TransferResult.Status.REJECTED);
        assertThat(fourth.rejectionReason()).isEqualTo(RejectionReason.FRAUD_SUSPECTED);
        assertThat(available(a)).isEqualTo(eur("97.00"));
        assertThat(reserved(a)).isEqualTo(eur("0.00"));
    }

    @Test
    void replayingACompletedTransferDoesNotDuplicateMoney() {
        AccountId a = newAccount("100.00");
        AccountId b = newAccount(null);
        TransferFunds command = new TransferFunds("key-" + UUID.randomUUID(), TransferId.newId(),
                a, b, eur("40.00"));
        transferFunds.handle(command);

        // The destination already credited this transfer, so the replay fails and rolls back
        assertThatThrownBy(() -> transferFunds.handle(command))
                .isInstanceOf(InvalidAccountOperationException.class);

        assertThat(available(a)).isEqualTo(eur("60.00"));
        assertThat(available(b)).isEqualTo(eur("40.00"));
        assertThat(reserved(a)).isEqualTo(eur("0.00"));
    }

    @Test
    void concurrentOppositeTransfersNeverCreateOrDestroyMoney() throws Exception {
        AccountId a = newAccount("100.00");
        AccountId b = newAccount("100.00");
        ExecutorService executor = Executors.newFixedThreadPool(6);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<TransferResult>> aToB = new ArrayList<>();
        List<Future<TransferResult>> bToA = new ArrayList<>();

        for (int i = 0; i < 3; i++) {
            aToB.add(executor.submit(() -> {
                start.await();
                return transfer(a, b, "1.00");
            }));
            bToA.add(executor.submit(() -> {
                start.await();
                return transfer(b, a, "1.00");
            }));
        }
        start.countDown();
        long completedAToB = countCompleted(aToB);
        long completedBToA = countCompleted(bToA);
        executor.shutdown();

        // Each completed transfer moved exactly 1.00, whatever the interleaving was
        assertThat(available(a)).isEqualTo(eur((100 - completedAToB + completedBToA) + ".00"));
        assertThat(available(b)).isEqualTo(eur((100 + completedAToB - completedBToA) + ".00"));
        assertThat(reserved(a)).isEqualTo(eur("0.00"));
        assertThat(reserved(b)).isEqualTo(eur("0.00"));
        assertThat(totalMoney(a, b)).isEqualTo(eur("200.00"));
    }

    private long countCompleted(List<Future<TransferResult>> futures) throws Exception {
        long completed = 0;
        for (Future<TransferResult> future : futures) {
            try {
                if (future.get().status() == TransferResult.Status.COMPLETED) {
                    completed++;
                }
            } catch (ExecutionException e) {
                // Running out of retries under contention is acceptable; any other failure is a bug
                if (!(e.getCause() instanceof ConcurrencyConflictException)) {
                    throw e;
                }
            }
        }
        return completed;
    }

    private AccountId newAccount(String initialBalance) {
        AccountId id = AccountId.newId();
        openAccount.handle(new OpenAccount(id, EUR));
        if (initialBalance != null) {
            depositFunds.handle(new DepositFunds(id, eur(initialBalance)));
        }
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

    private Money totalMoney(AccountId... ids) {
        Money total = Money.zero(EUR);
        for (AccountId id : ids) {
            Account account = accounts.find(id).orElseThrow();
            total = total.add(account.availableBalance()).add(account.reservedBalance());
        }
        return total;
    }

    private static Money eur(String amount) {
        return Money.of(amount, "EUR");
    }
}
