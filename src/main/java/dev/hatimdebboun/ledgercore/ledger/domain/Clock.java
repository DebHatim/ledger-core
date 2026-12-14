package dev.hatimdebboun.ledgercore.ledger.domain;

import java.time.Instant;

/**
 * Port that gives the domain the current time without depending on the system
 * clock. Production code provides an adapter backed by the real clock
 */
public interface Clock {
    Instant now();
}
