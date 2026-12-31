package dev.hatimdebboun.ledgercore.fraudcheck.domain;

/** A single fraud rule. */
@FunctionalInterface
public interface FraudRule {

    FraudCheckResult evaluate(TransferFacts facts);
}
