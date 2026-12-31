package dev.hatimdebboun.ledgercore.fraudcheck.application;

import dev.hatimdebboun.ledgercore.fraudcheck.domain.FraudCheckResult;
import dev.hatimdebboun.ledgercore.fraudcheck.domain.FraudChecker;
import dev.hatimdebboun.ledgercore.fraudcheck.domain.TransferFacts;

import java.time.Duration;

/** Gathers the facts about a transfer and runs the fraud rules. */
public class FraudCheckService {

    private final FraudChecker checker;
    private final RecentTransferActivity recentActivity;
    private final Duration velocityWindow;

    public FraudCheckService(FraudChecker checker, RecentTransferActivity recentActivity,
                             Duration velocityWindow) {
        this.checker = checker;
        this.recentActivity = recentActivity;
        this.velocityWindow = velocityWindow;
    }

    public FraudCheckResult check(FraudCheckRequest request) {
        int recentTransfers = recentActivity.countTransfersSince(
                request.source(), request.requestedAt().minus(velocityWindow));
        return checker.evaluate(new TransferFacts(
                request.source(), request.destination(), request.amount(), recentTransfers));
    }
}
