package dev.hatimdebboun.ledgercore.accounts.domain;

import dev.hatimdebboun.ledgercore.shared.AccountId;

/** Thrown when a change cannot be applied because earlier versions are missing. */
public class VersionGapException extends RuntimeException {

    public VersionGapException(AccountId accountId, int expectedVersion, int receivedVersion) {
        super("Account " + accountId + ": expected version " + expectedVersion
                + " but received " + receivedVersion);
    }
}
