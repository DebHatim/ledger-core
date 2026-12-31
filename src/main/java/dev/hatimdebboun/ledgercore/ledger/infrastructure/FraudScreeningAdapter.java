package dev.hatimdebboun.ledgercore.ledger.infrastructure;

import dev.hatimdebboun.ledgercore.fraudcheck.application.FraudCheckRequest;
import dev.hatimdebboun.ledgercore.fraudcheck.application.FraudCheckService;
import dev.hatimdebboun.ledgercore.fraudcheck.domain.FraudCheckResult;
import dev.hatimdebboun.ledgercore.ledger.application.FraudScreening;
import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;

/** {@link FraudScreening} adapter: the bridge between the ledger and fraudcheck contexts. */
@Slf4j
@Component
class FraudScreeningAdapter implements FraudScreening {

    private final FraudCheckService fraudCheckService;

    FraudScreeningAdapter(FraudCheckService fraudCheckService) {
        this.fraudCheckService = fraudCheckService;
    }

    @Override
    public boolean isAllowed(AccountId source, AccountId destination, Money amount, Instant at) {
        FraudCheckResult result = fraudCheckService.check(
                new FraudCheckRequest(source, destination, amount, at));
        if (!result.approved()) {
            log.info("Transfer from {} to {} rejected by the fraud rules: {}",
                    source, destination, result.reason());
        }
        return result.approved();
    }
}
