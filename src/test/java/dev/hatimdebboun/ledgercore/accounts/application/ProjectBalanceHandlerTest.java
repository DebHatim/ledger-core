package dev.hatimdebboun.ledgercore.accounts.application;

import dev.hatimdebboun.ledgercore.accounts.domain.AccountBalance;
import dev.hatimdebboun.ledgercore.accounts.domain.BalanceChange;
import dev.hatimdebboun.ledgercore.accounts.domain.VersionGapException;
import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;
import org.junit.jupiter.api.Test;

import java.util.Currency;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProjectBalanceHandlerTest {

    private static final Currency EUR = Currency.getInstance("EUR");

    private final InMemoryBalances balances = new InMemoryBalances();
    private final ProjectBalanceHandler handler = new ProjectBalanceHandler(balances);
    private final AccountId id = AccountId.newId();

    private static Money eur(String amount) {
        return Money.of(amount, "EUR");
    }

    @Test
    void anOpenedEventAtVersionOneCreatesTheBalance() {
        handler.handle(id, 1, new BalanceChange.Opened(EUR));

        AccountBalance balance = balances.find(id).orElseThrow();
        assertThat(balance.available()).isEqualTo(eur("0.00"));
        assertThat(balance.lastVersion()).isEqualTo(1);
    }

    @Test
    void aDuplicatedEventIsIgnored() {
        handler.handle(id, 1, new BalanceChange.Opened(EUR));
        handler.handle(id, 2, new BalanceChange.Credited(eur("10.00")));

        handler.handle(id, 2, new BalanceChange.Credited(eur("10.00")));

        assertThat(balances.find(id).orElseThrow().available()).isEqualTo(eur("10.00"));
    }

    @Test
    void aDuplicatedOpenedEventIsIgnored() {
        handler.handle(id, 1, new BalanceChange.Opened(EUR));
        handler.handle(id, 2, new BalanceChange.Credited(eur("10.00")));

        handler.handle(id, 1, new BalanceChange.Opened(EUR));

        assertThat(balances.find(id).orElseThrow().available()).isEqualTo(eur("10.00"));
    }

    @Test
    void anEventForAnUnknownAccountIsRejected() {
        assertThatThrownBy(() -> handler.handle(id, 2, new BalanceChange.Credited(eur("10.00"))))
                .isInstanceOf(VersionGapException.class);

        assertThat(balances.find(id)).isEmpty();
    }

    @Test
    void anOpenedEventWithAnUnexpectedVersionIsRejected() {
        assertThatThrownBy(() -> handler.handle(id, 3, new BalanceChange.Opened(EUR)))
                .isInstanceOf(VersionGapException.class);
    }

    private static class InMemoryBalances implements AccountBalanceRepository {

        private final Map<AccountId, AccountBalance> store = new HashMap<>();

        @Override
        public Optional<AccountBalance> find(AccountId accountId) {
            return Optional.ofNullable(store.get(accountId));
        }

        @Override
        public void save(AccountBalance balance) {
            store.put(balance.accountId(), balance);
        }
    }
}
