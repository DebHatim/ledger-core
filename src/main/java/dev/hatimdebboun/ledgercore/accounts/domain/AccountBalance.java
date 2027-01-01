package dev.hatimdebboun.ledgercore.accounts.domain;

import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;

import java.util.Currency;
import java.util.Objects;

/**
 * Read model of an account and its current balance, each change carries the version of the
 * event it comes from, so duplicates are ignored and gaps are detected instead of
 * silently corrupting the balance.
 */
public final class AccountBalance {

    private final AccountId accountId;
    private final Currency currency;
    private Money available;
    private Money reserved;
    private int lastVersion;

    private AccountBalance(AccountId accountId, Currency currency, Money available,
                           Money reserved, int lastVersion) {
        this.accountId = Objects.requireNonNull(accountId, "accountId must not be null");
        this.currency = Objects.requireNonNull(currency, "currency must not be null");
        this.available = Objects.requireNonNull(available, "available must not be null");
        this.reserved = Objects.requireNonNull(reserved, "reserved must not be null");
        this.lastVersion = lastVersion;
    }

    /** Creates the balance of a newly opened account. (frist event is version 1) */
    public static AccountBalance open(AccountId accountId, BalanceChange.Opened opened) {
        Money zero = Money.zero(opened.currency());
        return new AccountBalance(accountId, opened.currency(), zero, zero, 1);
    }

    /** Rebuilds a balance from what was stored. */
    public static AccountBalance restore(AccountId accountId, Currency currency, Money available,
                                         Money reserved, int lastVersion) {
        return new AccountBalance(accountId, currency, available, reserved, lastVersion);
    }

    /**
     * Applies the change if {@code version} is the next one, a version already applied is
     * ignored and a version that skips ahead throws {@link VersionGapException}.
     */
    public ApplyResult apply(int version, BalanceChange change) {
        if (version <= lastVersion) {
            return ApplyResult.DUPLICATE;
        }
        if (version != lastVersion + 1) {
            throw new VersionGapException(accountId, lastVersion + 1, version);
        }
        switch (change) {
            case BalanceChange.Opened opened ->
                    throw new IllegalStateException("Account " + accountId + " is already open");
            case BalanceChange.Credited credited ->
                    available = available.add(credited.amount());
            case BalanceChange.Reserved reservation -> {
                // Compute both values first so a failure cannot leave a half applied change
                Money newAvailable = available.subtract(reservation.amount());
                Money newReserved = reserved.add(reservation.amount());
                available = newAvailable;
                reserved = newReserved;
            }
            case BalanceChange.Settled settled ->
                    reserved = reserved.subtract(settled.amount());
            case BalanceChange.Released released -> {
                Money newReserved = reserved.subtract(released.amount());
                Money newAvailable = available.add(released.amount());
                reserved = newReserved;
                available = newAvailable;
            }
        }
        lastVersion = version;
        return ApplyResult.APPLIED;
    }

    public AccountId accountId() {
        return accountId;
    }

    public Currency currency() {
        return currency;
    }

    public Money available() {
        return available;
    }

    public Money reserved() {
        return reserved;
    }

    public int lastVersion() {
        return lastVersion;
    }
}
