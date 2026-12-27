package dev.hatimdebboun.ledgercore.ledger.infrastructure.outbox;

import dev.hatimdebboun.ledgercore.ledger.application.AccountRepository;
import dev.hatimdebboun.ledgercore.ledger.application.ConcurrencyConflictException;
import dev.hatimdebboun.ledgercore.ledger.domain.Account;
import dev.hatimdebboun.ledgercore.ledger.domain.Clock;
import dev.hatimdebboun.ledgercore.ledger.domain.command.DepositFunds;
import dev.hatimdebboun.ledgercore.ledger.domain.command.OpenAccount;
import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runs the outbox against a real PostgreSQL and a real Kafka started by Testcontainers. */
@Testcontainers
@SpringBootTest(properties = "ledger.outbox.poll-interval=PT0.2S")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class OutboxIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16");

    @Container
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:3.9.0")
            // Workaround for KAFKA-18281
            .withEnv("KAFKA_LISTENERS", "PLAINTEXT://:9092,BROKER://:9093,CONTROLLER://:9094");

    @DynamicPropertySource
    static void kafkaProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    private static final Currency EUR = Currency.getInstance("EUR");
    private static final Clock FIXED_CLOCK = () -> Instant.parse("2026-01-15T10:00:00Z");

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void savedEventsAreEventuallyPublishedToKafka() {
        AccountId id = AccountId.newId();
        Account account = Account.open(new OpenAccount(id, EUR), FIXED_CLOCK);
        account.deposit(new DepositFunds(id, Money.of("50.00", "EUR")));
        accountRepository.save(account);

        List<ConsumerRecord<String, String>> messages = consumeMessagesFor(id, 2);

        // Same key means same partition, so the order of the account's events is kept
        assertThat(messages).hasSize(2);
        assertThat(messages).extracting(message -> header(message, "event-type"))
                .containsExactly("AccountOpened", "FundsDeposited");
        assertThat(messages).extracting(message -> header(message, "event-id"))
                .containsExactly(id + ":1", id + ":2");
        assertThat(messages.get(0).value()).contains(id.toString());

        // Once Kafka acknowledged them, the rows are marked as published
        awaitUntil(() -> pendingRows(id) == 0);
    }

    @Test
    void aFailedSaveLeavesNothingInTheOutbox() {
        AccountId id = AccountId.newId();
        accountRepository.save(Account.open(new OpenAccount(id, EUR), FIXED_CLOCK));

        Account first = accountRepository.find(id).orElseThrow();
        Account second = accountRepository.find(id).orElseThrow();

        first.deposit(new DepositFunds(id, Money.of("10.00", "EUR")));
        accountRepository.save(first);

        second.deposit(new DepositFunds(id, Money.of("20.00", "EUR")));
        assertThatThrownBy(() -> accountRepository.save(second))
                .isInstanceOf(ConcurrencyConflictException.class);

        // Only the two persisted events have an outbox row; the rejected one left nothing
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM outbox WHERE aggregate_id = ?", Integer.class, id.value());
        assertThat(rows).isEqualTo(2);
    }

    private int pendingRows(AccountId id) {
        Integer pending = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM outbox WHERE aggregate_id = ? AND published_at IS NULL",
                Integer.class, id.value());
        return pending == null ? 0 : pending;
    }

    private List<ConsumerRecord<String, String>> consumeMessagesFor(AccountId id, int expected) {
        Map<String, Object> config = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "test-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        List<ConsumerRecord<String, String>> found = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(config)) {
            consumer.subscribe(List.of(OutboxConfiguration.ACCOUNT_EVENTS_TOPIC));
            long deadline = System.currentTimeMillis() + 20_000;
            while (found.size() < expected && System.currentTimeMillis() < deadline) {
                for (ConsumerRecord<String, String> message : consumer.poll(Duration.ofMillis(500))) {
                    // The topic is shared with other tests: keep only this account's events
                    if (id.toString().equals(message.key())) {
                        found.add(message);
                    }
                }
            }
        }
        return found;
    }

    private static String header(ConsumerRecord<String, String> message, String name) {
        return new String(message.headers().lastHeader(name).value(), StandardCharsets.UTF_8);
    }

    private static void awaitUntil(BooleanSupplier condition) {
        long deadline = System.currentTimeMillis() + 10_000;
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
        throw new AssertionError("Condition not met within 10 seconds");
    }
}