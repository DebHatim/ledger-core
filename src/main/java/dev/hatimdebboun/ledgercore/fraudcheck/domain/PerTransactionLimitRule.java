package dev.hatimdebboun.ledgercore.fraudcheck.domain;

import dev.hatimdebboun.ledgercore.shared.Money;

import java.util.Objects;

/** Rejects transfers above a maximum amount, and transfers in any other currency. */
public class PerTransactionLimitRule implements FraudRule {

    private final Money limit;

    public PerTransactionLimitRule(Money limit) {
        this.limit = Objects.requireNonNull(limit, "limit must not be null");
    }

    @Override
    public FraudCheckResult evaluate(TransferFacts facts) {
        Money amount = facts.amount();
        if (!amount.currency().equals(limit.currency())) {
            return FraudCheckResult.reject(
                    "Transfers in " + amount.currency() + " are not supported");
        }
        if (!limit.isGreaterThanOrEqualTo(amount)) {
            return FraudCheckResult.reject(
                    "Amount " + amount.amount() + " exceeds the limit of " + limit.amount());
        }
        return FraudCheckResult.approve();
    }
}
