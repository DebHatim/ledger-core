package dev.hatimdebboun.ledgercore.accounts.domain;

import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;
import org.junit.jupiter.api.Test;

import java.util.Currency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountBalanceTest {

    private static final AccountId ID = AccountId.newId();
    private static final Currency EUR = Currency.getInstance("EUR");

    private static Money eur(String amount) {
        return Money.of(amount, "EUR");
    }

    private static AccountBalance openBalance() {
        return AccountBalance.open(ID, new BalanceChange.Opened(EUR));
    }

    @Test
    void openingCreatesAZeroBalanceAtVersionOne() {
        AccountBalance balance = openBalance();

        assertThat(balance.available()).isEqualTo(eur("0.00"));
        assertThat(balance.reserved()).isEqualTo(eur("0.00"));
        assertThat(balance.lastVersion()).isEqualTo(1);
    }

    @Test
    void aCreditIncreasesTheAvailableBalance() {
        AccountBalance balance = openBalance();

        ApplyResult result = balance.apply(2, new BalanceChange.Credited(eur("100.00")));

        assertThat(result).isEqualTo(ApplyResult.APPLIED);
        assertThat(balance.available()).isEqualTo(eur("100.00"));
        assertThat(balance.lastVersion()).isEqualTo(2);
    }

    @Test
    void reservingMovesFundsToTheReservedBalance() {
        AccountBalance balance = openBalance();
        balance.apply(2, new BalanceChange.Credited(eur("100.00")));

        balance.apply(3, new BalanceChange.Reserved(eur("30.00")));

        assertThat(balance.available()).isEqualTo(eur("70.00"));
        assertThat(balance.reserved()).isEqualTo(eur("30.00"));
    }

    @Test
    void settlingRemovesTheReservation() {
        AccountBalance balance = openBalance();
        balance.apply(2, new BalanceChange.Credited(eur("100.00")));
        balance.apply(3, new BalanceChange.Reserved(eur("30.00")));

        balance.apply(4, new BalanceChange.Settled(eur("30.00")));

        assertThat(balance.available()).isEqualTo(eur("70.00"));
        assertThat(balance.reserved()).isEqualTo(eur("0.00"));
    }

    @Test
    void releasingGivesTheReservationBack() {
        AccountBalance balance = openBalance();
        balance.apply(2, new BalanceChange.Credited(eur("100.00")));
        balance.apply(3, new BalanceChange.Reserved(eur("30.00")));

        balance.apply(4, new BalanceChange.Released(eur("30.00")));

        assertThat(balance.available()).isEqualTo(eur("100.00"));
        assertThat(balance.reserved()).isEqualTo(eur("0.00"));
    }

    @Test
    void releasingZeroChangesNothingButTheVersion() {
        AccountBalance balance = openBalance();
        balance.apply(2, new BalanceChange.Credited(eur("100.00")));

        // A rejection for insufficient funds releases nothing
        balance.apply(3, new BalanceChange.Released(eur("0.00")));

        assertThat(balance.available()).isEqualTo(eur("100.00"));
        assertThat(balance.reserved()).isEqualTo(eur("0.00"));
        assertThat(balance.lastVersion()).isEqualTo(3);
    }

    @Test
    void aDuplicatedVersionIsIgnored() {
        AccountBalance balance = openBalance();
        balance.apply(2, new BalanceChange.Credited(eur("100.00")));

        ApplyResult result = balance.apply(2, new BalanceChange.Credited(eur("100.00")));

        assertThat(result).isEqualTo(ApplyResult.DUPLICATE);
        assertThat(balance.available()).isEqualTo(eur("100.00"));
        assertThat(balance.lastVersion()).isEqualTo(2);
    }

    @Test
    void anOlderVersionIsIgnored() {
        AccountBalance balance = openBalance();
        balance.apply(2, new BalanceChange.Credited(eur("100.00")));
        balance.apply(3, new BalanceChange.Credited(eur("50.00")));

        ApplyResult result = balance.apply(2, new BalanceChange.Credited(eur("100.00")));

        assertThat(result).isEqualTo(ApplyResult.DUPLICATE);
        assertThat(balance.available()).isEqualTo(eur("150.00"));
    }

    @Test
    void aGapInTheVersionsIsRejectedAndNothingChanges() {
        AccountBalance balance = openBalance();

        assertThatThrownBy(() -> balance.apply(3, new BalanceChange.Credited(eur("100.00"))))
                .isInstanceOf(VersionGapException.class);

        assertThat(balance.available()).isEqualTo(eur("0.00"));
        assertThat(balance.lastVersion()).isEqualTo(1);
    }

    @Test
    void openingAnAlreadyOpenAccountIsRejected() {
        AccountBalance balance = openBalance();

        assertThatThrownBy(() -> balance.apply(2, new BalanceChange.Opened(EUR)))
                .isInstanceOf(IllegalStateException.class);
    }
}
