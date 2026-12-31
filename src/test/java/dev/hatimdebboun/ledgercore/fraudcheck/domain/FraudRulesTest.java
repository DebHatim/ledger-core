package dev.hatimdebboun.ledgercore.fraudcheck.domain;

import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FraudRulesTest {

    private static final AccountId SOURCE = AccountId.newId();
    private static final AccountId DESTINATION = AccountId.newId();

    private static TransferFacts facts(String amount, String currency, int recentTransfers) {
        return new TransferFacts(SOURCE, DESTINATION, Money.of(amount, currency), recentTransfers);
    }

    @Nested
    class PerTransactionLimit {

        private final FraudRule rule = new PerTransactionLimitRule(Money.of("1000.00", "EUR"));

        @Test
        void approvesAnAmountBelowTheLimit() {
            assertThat(rule.evaluate(facts("999.99", "EUR", 0)).approved()).isTrue();
        }

        @Test
        void approvesAnAmountEqualToTheLimit() {
            assertThat(rule.evaluate(facts("1000.00", "EUR", 0)).approved()).isTrue();
        }

        @Test
        void rejectsAnAmountAboveTheLimit() {
            FraudCheckResult result = rule.evaluate(facts("1000.01", "EUR", 0));

            assertThat(result.approved()).isFalse();
            assertThat(result.reason()).contains("exceeds");
        }

        @Test
        void rejectsAnUnsupportedCurrency() {
            FraudCheckResult result = rule.evaluate(facts("10.00", "USD", 0));

            assertThat(result.approved()).isFalse();
            assertThat(result.reason()).contains("not supported");
        }
    }

    @Nested
    class Velocity {

        private final FraudRule rule = new VelocityRule(3);

        @Test
        void approvesWhileBelowTheMaximum() {
            assertThat(rule.evaluate(facts("10.00", "EUR", 2)).approved()).isTrue();
        }

        @Test
        void rejectsWhenTheMaximumWasAlreadyReached() {
            assertThat(rule.evaluate(facts("10.00", "EUR", 3)).approved()).isFalse();
        }

        @Test
        void rejectsAboveTheMaximum() {
            assertThat(rule.evaluate(facts("10.00", "EUR", 10)).approved()).isFalse();
        }
    }

    @Nested
    class Checker {

        private final FraudRule approving = facts -> FraudCheckResult.approve();

        @Test
        void approvesWhenEveryRuleApproves() {
            FraudChecker checker = new FraudChecker(List.of(approving, approving));

            assertThat(checker.evaluate(facts("10.00", "EUR", 0)).approved()).isTrue();
        }

        @Test
        void theFirstRejectionWins() {
            FraudChecker checker = new FraudChecker(List.of(
                    approving,
                    facts -> FraudCheckResult.reject("first"),
                    facts -> FraudCheckResult.reject("second")));

            FraudCheckResult result = checker.evaluate(facts("10.00", "EUR", 0));

            assertThat(result.approved()).isFalse();
            assertThat(result.reason()).isEqualTo("first");
        }
    }
}
