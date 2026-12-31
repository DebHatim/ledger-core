package dev.hatimdebboun.ledgercore.fraudcheck.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.Duration;

/** Fraud rule settings, bound from the {@code fraudcheck.*} properties. */
@ConfigurationProperties(prefix = "fraudcheck")
public record FraudCheckProperties(BigDecimal maxTransferAmount, String currency,
                                   int velocityMaxTransfers, Duration velocityWindow) {
}
