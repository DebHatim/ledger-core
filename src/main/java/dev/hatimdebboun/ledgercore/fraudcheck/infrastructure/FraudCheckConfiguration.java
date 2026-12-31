package dev.hatimdebboun.ledgercore.fraudcheck.infrastructure;

import dev.hatimdebboun.ledgercore.fraudcheck.application.FraudCheckService;
import dev.hatimdebboun.ledgercore.fraudcheck.application.RecentTransferActivity;
import dev.hatimdebboun.ledgercore.fraudcheck.domain.FraudChecker;
import dev.hatimdebboun.ledgercore.fraudcheck.domain.PerTransactionLimitRule;
import dev.hatimdebboun.ledgercore.fraudcheck.domain.VelocityRule;
import dev.hatimdebboun.ledgercore.shared.Money;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Currency;
import java.util.List;

/** Wires the framework-free fraud check classes as Spring beans. */
@Configuration
@EnableConfigurationProperties(FraudCheckProperties.class)
class FraudCheckConfiguration {

    @Bean
    FraudChecker fraudChecker(FraudCheckProperties properties) {
        Money limit = new Money(properties.maxTransferAmount(),
                Currency.getInstance(properties.currency()));
        return new FraudChecker(List.of(
                new PerTransactionLimitRule(limit),
                new VelocityRule(properties.velocityMaxTransfers())));
    }

    @Bean
    FraudCheckService fraudCheckService(FraudChecker checker, RecentTransferActivity recentActivity,
                                        FraudCheckProperties properties) {
        return new FraudCheckService(checker, recentActivity, properties.velocityWindow());
    }
}
