package dev.hatimdebboun.ledgercore.fraudcheck.application;

import dev.hatimdebboun.ledgercore.shared.AccountId;

import java.time.Instant;

/** Port: how much activity an account had recently. Implemented by whoever owns that data. */
public interface RecentTransferActivity {

    /** Number of transfers the account initiated since the given moment. */
    int countTransfersSince(AccountId accountId, Instant since);
}
