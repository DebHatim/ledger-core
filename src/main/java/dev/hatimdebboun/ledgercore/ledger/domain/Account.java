package dev.hatimdebboun.ledgercore.ledger.domain;

import dev.hatimdebboun.ledgercore.ledger.domain.command.*;
import dev.hatimdebboun.ledgercore.ledger.domain.event.*;
import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;
import dev.hatimdebboun.ledgercore.shared.TransferId;

import java.util.*;

/**
 * Event-sourced account aggregate.
 *
 * <p>The state is never stored directly: it is rebuilt by replaying the account's
 * events. Command methods only validate business rules and record new events;
 * every state change happens in {@link #apply(AccountEvent)}.
 *
 * <p>The moment of each new event comes from the injected {@link Clock}, so the
 * aggregate never reads the system clock directly.
 */
public final class Account {

    private final Clock clock;

    private AccountId id;
    private Currency currency;
    private Money available;
    private final Map<TransferId, Money> reservations = new HashMap<>();
    private final Set<TransferId> creditedTransfers = new HashSet<>();

    /** Number of events applied so far */
    private int version;
    private final List<AccountEvent> uncommittedEvents = new ArrayList<>();

    private Account(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock cannot be null");
    }

    /** Opens a new account with zero balance. */
    public static Account open(OpenAccount command, Clock clock) {
        Account account = new Account(clock);
        account.record(new AccountOpened(command.accountId(), command.currency(), clock.now()));
        return account;
    }

    /** Rebuilds an account from its persisted event history. */
    public static Account rehydrate(List<AccountEvent> history, Clock clock) {
        if (history == null || history.isEmpty()) {
            throw new IllegalArgumentException("History must contain at least one event");
        }
        if (!(history.get(0) instanceof AccountOpened)) {
            throw new IllegalArgumentException("History must start with AccountOpened");
        }
        Account account = new Account(clock);
        history.forEach(account::apply);
        return account;
    }

    // -- Commands section

    public void deposit(DepositFunds command) {
        requireSameAccount(command.accountId());
        requireValidAmount(command.amount());
        record(new FundsDeposited(id, command.amount(), clock.now()));
    }

    /** Reserves funds for a transfer. If the balance is not enough, a TransferRejected event is recorded instead of throwing. */
    public void reserveFunds(ReserveFunds command) {
        requireSameAccount(command.accountId());
        requireValidAmount(command.amount());
        if (reservations.containsKey(command.transferId())) {
            throw new InvalidAccountOperationException(
                    "Funds already reserved for transfer " + command.transferId());
        }
        if (!available.isGreaterThanOrEqualTo(command.amount())) {
            record(new TransferRejected(id, command.transferId(), Money.zero(currency),
                    RejectionReason.INSUFFICIENT_FUNDS, clock.now()));
            return;
        }
        record(new FundsReserved(id, command.transferId(), command.amount(), clock.now()));
    }

    /** Credits funds received from an incoming transfer. */
    public void creditFunds(CreditFunds command) {
        requireSameAccount(command.accountId());
        requireValidAmount(command.amount());
        if (creditedTransfers.contains(command.transferId())) {
            throw new InvalidAccountOperationException(
                    "Transfer " + command.transferId() + " was already credited");
        }
        record(new FundsCredited(id, command.transferId(), command.amount(), clock.now()));
    }

    /** Turns a reservation into a final debit. */
    public void completeTransfer(CompleteTransfer command) {
        requireSameAccount(command.accountId());
        Money reserved = requireReservation(command.transferId());
        record(new TransferCompleted(id, command.transferId(), reserved, clock.now()));
    }

    /** Releases a reservation after a failed transfer. */
    public void rejectTransfer(RejectTransfer command) {
        requireSameAccount(command.accountId());
        Money reserved = requireReservation(command.transferId());
        record(new TransferRejected(id, command.transferId(), reserved, command.reason(),
                clock.now()));
    }

    // -- Queries section

    public AccountId id() {
        return id;
    }

    public Currency currency() {
        return currency;
    }

    /** Balance that can still be spent. */
    public Money availableBalance() {
        return available;
    }

    /** Funds locked by transfers that are not yet completed or rejected. */
    public Money reservedBalance() {
        return reservations.values().stream().reduce(Money.zero(currency), Money::add);
    }

    /** Version already persisted: the value the event store checks for optimistic concurrency. */
    public int committedVersion() {
        return version - uncommittedEvents.size();
    }

    public List<AccountEvent> uncommittedEvents() {
        return Collections.unmodifiableList(uncommittedEvents);
    }

    /** To be called once the uncommitted events have been persisted. */
    public void markEventsCommitted() {
        uncommittedEvents.clear();
    }

    // -- Internals Section

    private void record(AccountEvent event) {
        apply(event);
        uncommittedEvents.add(event);
    }

    private void apply(AccountEvent event) {
        switch (event) {
            case AccountOpened e -> {
                id = e.accountId();
                currency = e.currency();
                available = Money.zero(e.currency());
            }
            case FundsDeposited e -> available = available.add(e.amount());
            case FundsReserved e -> {
                available = available.subtract(e.amount());
                reservations.put(e.transferId(), e.amount());
            }
            case FundsCredited e -> {
                available = available.add(e.amount());
                creditedTransfers.add(e.transferId());
            }
            case TransferCompleted e -> reservations.remove(e.transferId());
            case TransferRejected e -> {
                reservations.remove(e.transferId());
                available = available.add(e.releasedAmount());
            }
        }
        version++;
    }

    private void requireSameAccount(AccountId commandAccountId) {
        if (!id.equals(commandAccountId)) {
            throw new InvalidAccountOperationException(
                    "Command for account " + commandAccountId + " sent to account " + id);
        }
    }

    private void requireValidAmount(Money amount) {
        if (!amount.currency().equals(currency)) {
            throw new InvalidAccountOperationException(
                    "Currency " + amount.currency() + " does not match account currency " + currency);
        }
        if (!amount.isPositive()) {
            throw new InvalidAccountOperationException("Amount must be positive");
        }
    }

    private Money requireReservation(TransferId transferId) {
        Money reserved = reservations.get(transferId);
        if (reserved == null) {
            throw new InvalidAccountOperationException(
                    "No reserved funds for transfer " + transferId);
        }
        return reserved;
    }

}
