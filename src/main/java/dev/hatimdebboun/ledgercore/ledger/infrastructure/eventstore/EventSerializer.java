package dev.hatimdebboun.ledgercore.ledger.infrastructure.eventstore;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import dev.hatimdebboun.ledgercore.ledger.domain.event.AccountEvent;
import dev.hatimdebboun.ledgercore.ledger.domain.event.AccountOpened;
import dev.hatimdebboun.ledgercore.ledger.domain.event.FundsCredited;
import dev.hatimdebboun.ledgercore.ledger.domain.event.FundsDeposited;
import dev.hatimdebboun.ledgercore.ledger.domain.event.FundsReserved;
import dev.hatimdebboun.ledgercore.ledger.domain.event.TransferCompleted;
import dev.hatimdebboun.ledgercore.ledger.domain.event.TransferRejected;
import org.springframework.stereotype.Component;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

/**
 * Converts domain events to and from the JSON stored in the event store.
 *
 * <p>It uses its own mapper, isolated from the application-wide one, so changing
 * the web configuration can never alter how events are persisted. The stored
 * event type is a fixed name, so renaming a Java class does not break old rows.
 */
@Component
class EventSerializer {

    private static final Map<String, Class<? extends AccountEvent>> TYPES = Map.of(
            "AccountOpened", AccountOpened.class,
            "FundsDeposited", FundsDeposited.class,
            "FundsReserved", FundsReserved.class,
            "FundsCredited", FundsCredited.class,
            "TransferCompleted", TransferCompleted.class,
            "TransferRejected", TransferRejected.class);

    private final JsonMapper mapper = JsonMapper.builder()
            // Only record components are persisted, not derived methods like Money.isPositive()
            .changeDefaultVisibility(checker ->
                    checker.withIsGetterVisibility(JsonAutoDetect.Visibility.NONE))
            // Tolerate unknown fields so events can gain fields in the future
            // (already the default in Jackson 3, kept explicit on purpose)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    String typeOf(AccountEvent event) {
        return switch (event) {
            case AccountOpened e -> "AccountOpened";
            case FundsDeposited e -> "FundsDeposited";
            case FundsReserved e -> "FundsReserved";
            case FundsCredited e -> "FundsCredited";
            case TransferCompleted e -> "TransferCompleted";
            case TransferRejected e -> "TransferRejected";
        };
    }

    String serialize(AccountEvent event) {
        return mapper.writeValueAsString(event);
    }

    AccountEvent deserialize(String eventType, String payload) {
        Class<? extends AccountEvent> eventClass = TYPES.get(eventType);
        if (eventClass == null) {
            throw new IllegalStateException("Unknown event type in event store: " + eventType);
        }
        return mapper.readValue(payload, eventClass);
    }
}