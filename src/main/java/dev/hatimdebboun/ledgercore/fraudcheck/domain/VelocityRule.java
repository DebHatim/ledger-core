package dev.hatimdebboun.ledgercore.fraudcheck.domain;

/** Rejects a transfer when the source account already made too many recent transfers. */
public class VelocityRule implements FraudRule {

    private final int maxTransfers;

    public VelocityRule(int maxTransfers) {
        if (maxTransfers <= 0) {
            throw new IllegalArgumentException("maxTransfers must be positive");
        }
        this.maxTransfers = maxTransfers;
    }

    @Override
    public FraudCheckResult evaluate(TransferFacts facts) {
        // recentTransferCount does not include the transfer being evaluated
        if (facts.recentTransferCount() >= maxTransfers) {
            return FraudCheckResult.reject("Too many transfers in a short period (max "
                    + maxTransfers + ")");
        }
        return FraudCheckResult.approve();
    }
}
