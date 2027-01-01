package dev.hatimdebboun.ledgercore.accounts.infrastructure;

import dev.hatimdebboun.ledgercore.accounts.domain.BalanceChange;
import dev.hatimdebboun.ledgercore.shared.Money;
import org.springframework.stereotype.Component;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.Currency;

/**
 * This is an anti-corruption layer because it reads the JSON published by the ledger with this context's own
 * small classes, so the accounts context does not depend on the ledger domain. Only reads the fields
 * it needs and ignores the rest.
 */
@Component
class LedgerEventTranslator {

    private final JsonMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    BalanceChange translate(String eventType, String payload) {
        return switch (eventType) {
            case "AccountOpened" -> new BalanceChange.Opened(
                    Currency.getInstance(read(payload, OpenedPayload.class).currency()));
            case "FundsDeposited", "FundsCredited" -> new BalanceChange.Credited(
                    read(payload, AmountPayload.class).amount().toMoney());
            case "FundsReserved" -> new BalanceChange.Reserved(
                    read(payload, AmountPayload.class).amount().toMoney());
            case "TransferCompleted" -> new BalanceChange.Settled(
                    read(payload, AmountPayload.class).amount().toMoney());
            case "TransferRejected" -> new BalanceChange.Released(
                    read(payload, ReleasePayload.class).releasedAmount().toMoney());
            default -> throw new IllegalArgumentException("Unknown ledger event type: " + eventType);
        };
    }

    private <T> T read(String payload, Class<T> type) {
        return mapper.readValue(payload, type);
    }

    record OpenedPayload(String currency) {
    }

    record AmountPayload(MoneyPayload amount) {
    }

    record ReleasePayload(MoneyPayload releasedAmount) {
    }

    record MoneyPayload(BigDecimal amount, String currency) {

        Money toMoney() {
            return new Money(amount, Currency.getInstance(currency));
        }
    }
}
