package dev.hatimdebboun.ledgercore.shared;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Objects;

/**
 * Immutable monetary amount. The scale is fixed by the currency, so two equal
 * amounts are always equal as objects (10.5 and 10.50 EUR are the same).
 */
public record Money (BigDecimal amount, Currency currency) {

    public Money {
        Objects.requireNonNull(amount, "Amount must not be null");
        Objects.requireNonNull(currency, "Currency must not be null");
        // Returns the default number of decimal for the currency
        int scale = currency.getDefaultFractionDigits();
        // If the fraction digits are below 0, we throw an exception to indicate that the amount is invalid for the given currency.
        if (scale < 0) {
            throw new IllegalArgumentException("Currency has no fraction digits defined: " + currency);
        }
        try {
            // Reject extra decimals instead of silently rounding money
            amount = amount.setScale(scale, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Amount " + amount + " has more decimals than " + currency + " allows", e);
        }
    }

    /** Creates a Money instance from string inputs, converting amount to BigDecimal and currencyCode to Currency. */
    public static Money of(String amount, String currencyCode) {
        return new Money(new BigDecimal(amount), Currency.getInstance(currencyCode));
    }

    public static Money zero(Currency currency) {
        return new Money(BigDecimal.ZERO, currency);
    }

    public Money add(Money other) {
        requireSameCurrency(other);
        return new Money(amount.add(other.amount), currency);
    }

    public Money subtract(Money other) {
        requireSameCurrency(other);
        return new Money(amount.subtract(other.amount), currency);
    }

    public boolean isPositive() {
        return amount.compareTo(BigDecimal.ZERO) > 0;
    }

    public boolean isGreaterThanOrEqualTo(Money other) {
        requireSameCurrency(other);
        return amount.compareTo(other.amount) >= 0;
    }

    private void requireSameCurrency(Money other) {
        Objects.requireNonNull(other, "Other must not be null");
        if (!currency.equals(other.currency)) {
            throw new IllegalArgumentException("Currencies are not the same: " + currency + " vs " + other.currency);
        }
    }
}
