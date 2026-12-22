package dev.hatimdebboun.ledgercore.ledger.domain.event;

import dev.hatimdebboun.ledgercore.shared.AccountId;

import java.time.Instant;

/**
 * Immutable fact that happened to an account. Together, the events of an account
 * are the only source of truth for its state.
 */
public sealed interface AccountEvent permits AccountOpened, FundsDeposited, FundsReserved, FundsCredited,
        TransferCompleted, TransferRejected {

    AccountId accountId();

    /** Moment the business fact happened (not the moment it is persisted). */
    Instant occurredAt();
}
