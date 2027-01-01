package dev.hatimdebboun.ledgercore.accounts.infrastructure;

import dev.hatimdebboun.ledgercore.accounts.application.ProjectBalanceHandler;
import dev.hatimdebboun.ledgercore.accounts.domain.BalanceChange;
import dev.hatimdebboun.ledgercore.shared.AccountId;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

/**
 * Consumes the events the ledger publishes and updates the read model. Kafka delivers
 * at least once, so the handler ignores versions it has already applied.
 */
@Component
class AccountEventsListener {

    // Name of the topic the ledger publishes in
    private static final String ACCOUNT_EVENTS_TOPIC = "ledger.account-events";

    private final ProjectBalanceHandler handler;
    private final LedgerEventTranslator translator;

    AccountEventsListener(ProjectBalanceHandler handler, LedgerEventTranslator translator) {
        this.handler = handler;
        this.translator = translator;
    }

    @KafkaListener(topics = ACCOUNT_EVENTS_TOPIC, groupId = "accounts-read-model")
    @Transactional
    public void onEvent(ConsumerRecord<String, String> record) {
        AccountId accountId = AccountId.of(record.key());
        // event id is ("accountId:version")
        int version = versionOf(header(record, "event-id"));
        BalanceChange change = translator.translate(header(record, "event-type"), record.value());
        handler.handle(accountId, version, change);
    }

    private static String header(ConsumerRecord<String, String> record, String name) {
        Header header = record.headers().lastHeader(name);
        if (header == null) {
            throw new IllegalArgumentException("Missing header: " + name);
        }
        return new String(header.value(), StandardCharsets.UTF_8);
    }

    private static int versionOf(String eventId) {
        return Integer.parseInt(eventId.substring(eventId.lastIndexOf(':') + 1));
    }
}
