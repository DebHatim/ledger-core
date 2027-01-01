package dev.hatimdebboun.ledgercore.accounts.domain;

import dev.hatimdebboun.ledgercore.shared.Money;

import java.util.Currency;
import java.util.Objects;

/** A change to an account's balance. */
public sealed interface BalanceChange {

    /** The account was opened with zero balance. */
    record Opened(Currency currency) implements BalanceChange {
        public Opened {
            Objects.requireNonNull(currency, "currency must not be null");
        }
    }

    /** Money added to the available balance, deposit or incoming transfer. */
    record Credited(Money amount) implements BalanceChange {
        public Credited {
            Objects.requireNonNull(amount, "amount must not be null");
        }
    }

    /** Money moved from the available balance to the reserved balance. */
    record Reserved(Money amount) implements BalanceChange {
        public Reserved {
            Objects.requireNonNull(amount, "amount must not be null");
        }
    }

    /** A reservation became a final debit. */
    record Settled(Money amount) implements BalanceChange {
        public Settled {
            Objects.requireNonNull(amount, "amount must not be null");
        }
    }

    /** A reservation was given back to the available balance (the amount may be zero). */
    record Released(Money amount) implements BalanceChange {
        public Released {
            Objects.requireNonNull(amount, "amount must not be null");
        }
    }
}
