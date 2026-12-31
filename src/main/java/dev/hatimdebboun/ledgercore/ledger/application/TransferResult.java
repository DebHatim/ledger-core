package dev.hatimdebboun.ledgercore.ledger.application;

import dev.hatimdebboun.ledgercore.ledger.domain.RejectionReason;
import dev.hatimdebboun.ledgercore.shared.TransferId;

/** Business outcome of a transfer. A rejection is a normal result, not an error. */
public record TransferResult(TransferId transferId, Status status, RejectionReason rejectionReason) {

    public enum Status {
        COMPLETED,
        REJECTED
    }

    public static TransferResult completed(TransferId transferId) {
        return new TransferResult(transferId, Status.COMPLETED, null);
    }

    /** {@code rejectionReason} is null when the transfer was completed. */
    public static TransferResult rejected(TransferId transferId, RejectionReason reason) {
        return new TransferResult(transferId, Status.REJECTED, reason);
    }
}
