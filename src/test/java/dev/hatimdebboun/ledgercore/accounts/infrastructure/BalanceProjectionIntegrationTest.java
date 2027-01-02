package dev.hatimdebboun.ledgercore.accounts.infrastructure;

import dev.hatimdebboun.ledgercore.accounts.application.BalanceQuery;
import dev.hatimdebboun.ledgercore.ledger.application.AccountRepository;
import dev.hatimdebboun.ledgercore.ledger.application.DepositFundsHandler;
import dev.hatimdebboun.ledgercore.ledger.application.OpenAccountHandler;
import dev.hatimdebboun.ledgercore.ledger.application.TransferFundsHandler;
import dev.hatimdebboun.ledgercore.ledger.domain.Account;
import dev.hatimdebboun.ledgercore.ledger.domain.command.DepositFunds;
import dev.hatimdebboun.ledgercore.ledger.domain.command.OpenAccount;
import dev.hatimdebboun.ledgercore.ledger.domain.command.TransferFunds;
import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;
import dev.hatimdebboun.ledgercore.shared.TransferId;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End to end projection test from ledger operations through outbox and Kafka to the read model,
 * using real PostgreSQL and Kafka instances
 */
@Testcontainers
@SpringBootTest(properties = {
        "ledger.outbox.poll-interval=PT0.2S",
        "accounts.read-model.retry-interval-ms=100",
        "ledger.locks.enabled=false"
})
// Close the Spring context right after this class, while the containers are still running
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class BalanceProjectionIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16");

    @Container
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:3.9.0")
            .withEnv("KAFKA_LISTENERS", "PLAINTEXT://:9092,BROKER://:9093,CONTROLLER://:9094");

    @DynamicPropertySource
    static void kafkaProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    private static final Currency EUR = Currency.getInstance("EUR");
    private static final String EVENTS_TOPIC = "ledger.account-events";
    private static final String DEAD_LETTER_TOPIC = "ledger.account-events.DLT";

    @Autowired
    private OpenAccountHandler openAccount;

    @Autowired
    private DepositFundsHandler depositFunds;

    @Autowired
    private TransferFundsHandler transferFunds;

    @Autowired
    private AccountRepository ledgerAccounts;

    @Autowired
    private BalanceQuery balanceQuery;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Test
    void theReadModelMatchesTheStateRebuiltFromTheEventStore() {
        AccountId a = newAccount("100.00");
        AccountId b = newAccount(null);

        transferFunds.handle(transfer(a, b, "40.00"));
        // Only 60 are left so this one is rejected for insufficient funds
        transferFunds.handle(transfer(a, b, "500.00"));

        awaitUntil(() -> projectionMatchesEventStore(a) && projectionMatchesEventStore(b));
        assertThat(balanceQuery.balanceOf(a).orElseThrow().available()).isEqualTo(eur("60.00"));
        assertThat(balanceQuery.balanceOf(b).orElseThrow().available()).isEqualTo(eur("40.00"));
    }

    @Test
    void aDuplicatedMessageDoesNotChangeTheBalance() throws Exception {
        AccountId id = newAccount("50.00");
        awaitUntil(() -> lastVersionOf(id) == 2);

        // Same message as version 2 (deposit), delivered again
        sendRaw(id, "FundsDeposited", id + ":2", depositPayload(id, "50.00"));
        depositFunds.handle(new DepositFunds(id, eur("10.00")));
        awaitUntil(() -> lastVersionOf(id) == 3);

        // If the duplicate had been applied, the balance would be 110
        assertThat(balanceQuery.balanceOf(id).orElseThrow().available()).isEqualTo(eur("60.00"));
    }

    @Test
    void aVersionGapEndsInTheDeadLetterTopicAndLeavesTheBalanceUntouched() throws Exception {
        AccountId id = newAccount(null);
        awaitUntil(() -> lastVersionOf(id) == 1);

        // Versions 2 to 4 are missing
        sendRaw(id, "FundsDeposited", id + ":5", depositPayload(id, "99.00"));

        List<ConsumerRecord<String, String>> deadLetters = consume(DEAD_LETTER_TOPIC, id, 1);
        assertThat(deadLetters).hasSize(1);
        assertThat(balanceQuery.balanceOf(id).orElseThrow().lastVersion()).isEqualTo(1);
        assertThat(balanceQuery.balanceOf(id).orElseThrow().available()).isEqualTo(eur("0.00"));
    }

    private boolean projectionMatchesEventStore(AccountId id) {
        Account account = ledgerAccounts.find(id).orElseThrow();
        return balanceQuery.balanceOf(id)
                .map(view -> view.available().equals(account.availableBalance())
                        && view.reserved().equals(account.reservedBalance())
                        && view.lastVersion() == account.committedVersion())
                .orElse(false);
    }

    private int lastVersionOf(AccountId id) {
        return balanceQuery.balanceOf(id).map(view -> view.lastVersion()).orElse(0);
    }

    private AccountId newAccount(String initialBalance) {
        AccountId id = AccountId.newId();
        openAccount.handle(new OpenAccount(id, EUR));
        if (initialBalance != null) {
            depositFunds.handle(new DepositFunds(id, eur(initialBalance)));
        }
        return id;
    }

    private TransferFunds transfer(AccountId from, AccountId to, String amount) {
        return new TransferFunds("key-" + UUID.randomUUID(), TransferId.newId(), from, to,
                eur(amount));
    }

    private static String depositPayload(AccountId id, String amount) {
        return "{\"accountId\":{\"value\":\"" + id + "\"},"
                + "\"amount\":{\"amount\":" + amount + ",\"currency\":\"EUR\"},"
                + "\"occurredAt\":\"2026-01-15T10:00:00Z\"}";
    }

    private void sendRaw(AccountId id, String eventType, String eventId, String payload)
            throws Exception {
        ProducerRecord<String, String> message =
                new ProducerRecord<>(EVENTS_TOPIC, id.toString(), payload);
        message.headers().add("event-type", eventType.getBytes(StandardCharsets.UTF_8));
        message.headers().add("event-id", eventId.getBytes(StandardCharsets.UTF_8));
        kafkaTemplate.send(message).get(10, TimeUnit.SECONDS);
    }

    private List<ConsumerRecord<String, String>> consume(String topic, AccountId id, int expected) {
        Map<String, Object> config = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "test-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        List<ConsumerRecord<String, String>> found = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(config)) {
            consumer.subscribe(List.of(topic));
            long deadline = System.currentTimeMillis() + 30_000;
            while (found.size() < expected && System.currentTimeMillis() < deadline) {
                for (ConsumerRecord<String, String> message : consumer.poll(Duration.ofMillis(500))) {
                    // The topic is shared with other tests: keep only this account's messages
                    if (id.toString().equals(message.key())) {
                        found.add(message);
                    }
                }
            }
        }
        return found;
    }

    // The first message can take a few seconds because the consumer group has to be formed first
    private static void awaitUntil(BooleanSupplier condition) {
        long deadline = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < deadline) {
            if (condition.getAsBoolean()) {
                return;
            }
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting", e);
            }
        }
        throw new AssertionError("Condition not met within 30 seconds");
    }

    private static Money eur(String amount) {
        return Money.of(amount, "EUR");
    }
}
