package dev.hatimdebboun.ledgercore.ledger.application;

import dev.hatimdebboun.ledgercore.ledger.domain.Account;
import dev.hatimdebboun.ledgercore.ledger.domain.Clock;
import dev.hatimdebboun.ledgercore.ledger.domain.RejectionReason;
import dev.hatimdebboun.ledgercore.ledger.domain.command.CompleteTransfer;
import dev.hatimdebboun.ledgercore.ledger.domain.command.CreditFunds;
import dev.hatimdebboun.ledgercore.ledger.domain.command.RejectTransfer;
import dev.hatimdebboun.ledgercore.ledger.domain.command.ReserveFunds;
import dev.hatimdebboun.ledgercore.ledger.domain.command.TransferFunds;
import dev.hatimdebboun.ledgercore.ledger.domain.event.TransferRejected;
import dev.hatimdebboun.ledgercore.shared.TransferId;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Use case: move money between two accounts.
 *
 * <p>The whole flow runs in a single database transaction together with the outbox rows, so a crash can never
 * leave money half moved. Business rejections are committed and a concurrency conflict rolls everything back
 * and the transfer is retried.
 */
public class TransferFundsHandler {

    private static final int MAX_ATTEMPTS = 3;

    private final AccountRepository accounts;
    private final FraudScreening fraudScreening;
    private final TransactionRunner transactions;
    private final AccountLocks locks;
    private final Clock clock;

    public TransferFundsHandler(AccountRepository accounts, FraudScreening fraudScreening,
                                TransactionRunner transactions, AccountLocks locks, Clock clock) {
        this.accounts = accounts;
        this.fraudScreening = fraudScreening;
        this.transactions = transactions;
        this.locks = locks;
        this.clock = clock;
    }

    /**
     * @throws AccountNotFoundException if the source account does not exist
     * @throws ConcurrencyConflictException if the accounts kept changing after all the attempts
     */
    public TransferResult handle(TransferFunds command) {
        return locks.withLocks(
                List.of(command.sourceAccountId(), command.destinationAccountId()),
                () -> handleWithRetries(command));
    }

    private TransferResult handleWithRetries(TransferFunds command) {
        int attempt = 1;
        while (true) {
            try {
                return transactions.execute(() -> process(command));
            } catch (ConcurrencyConflictException e) {
                if (attempt++ >= MAX_ATTEMPTS) {
                    throw e;
                }
            }
        }
    }

    private TransferResult process(TransferFunds command) {
        TransferId transferId = command.transferId();
        Account source = accounts.find(command.sourceAccountId())
                .orElseThrow(() -> new AccountNotFoundException(command.sourceAccountId()));

        source.reserveFunds(new ReserveFunds(source.id(), transferId, command.amount()));
        if (wasRejected(source, transferId)) {
            // Not enough funds: the account already recorded the rejection
            accounts.save(source);
            return TransferResult.rejected(transferId, RejectionReason.INSUFFICIENT_FUNDS);
        }

        // Checked after reserving so that a rejection leaves a trail
        if (!fraudScreening.isAllowed(source.id(), command.destinationAccountId(),
                command.amount(), clock.now())) {
            return reject(source, transferId, RejectionReason.FRAUD_SUSPECTED);
        }

        Optional<Account> destination = accounts.find(command.destinationAccountId());
        if (destination.isEmpty()
                || !destination.get().currency().equals(command.amount().currency())) {
            return reject(source, transferId, RejectionReason.CREDIT_FAILED);
        }

        destination.get().creditFunds(
                new CreditFunds(destination.get().id(), transferId, command.amount()));
        source.completeTransfer(new CompleteTransfer(source.id(), transferId));
        saveInOrder(source, destination.get());
        return TransferResult.completed(transferId);
    }

    private TransferResult reject(Account source, TransferId transferId, RejectionReason reason) {
        source.rejectTransfer(new RejectTransfer(source.id(), transferId, reason));
        accounts.save(source);
        return TransferResult.rejected(transferId, reason);
    }

    private boolean wasRejected(Account account, TransferId transferId) {
        return account.uncommittedEvents().stream()
                .anyMatch(event -> event instanceof TransferRejected rejected
                        && rejected.transferId().equals(transferId));
    }

    private void saveInOrder(Account first, Account second) {
        // Always write the accounts in the same order (by ID): two opposite transfers
        // running at the same time can then never wait for each other
        List<Account> ordered = List.of(first, second).stream()
                .sorted(Comparator.comparing((Account account) -> account.id().value()))
                .toList();
        ordered.forEach(accounts::save);
    }
}
