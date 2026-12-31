package dev.hatimdebboun.ledgercore.fraudcheck.domain;

import java.util.List;

/** Runs the rules in order. */
public class FraudChecker {

    private final List<FraudRule> rules;

    public FraudChecker(List<FraudRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public FraudCheckResult evaluate(TransferFacts facts) {
        for (FraudRule rule : rules) {
            FraudCheckResult result = rule.evaluate(facts);
            if (!result.approved()) {
                return result;
            }
        }
        return FraudCheckResult.approve();
    }
}
