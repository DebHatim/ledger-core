package dev.hatimdebboun.ledgercore.ledger.infrastructure;

import dev.hatimdebboun.ledgercore.ledger.domain.Clock;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** {@link Clock} adapter backed by the real system clock. */
@Component
public class SystemClock implements Clock {

    @Override
    public Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
