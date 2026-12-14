package dev.hatimdebboun.ledgercore.shared;

import java.util.Objects;
import java.util.UUID;

/** Unique identifier of an account. */
public record AccountId (UUID value) {

    public AccountId {
        Objects.requireNonNull(value, "AccountId value cannot be null");
    }

    public static AccountId newId() {
        return new AccountId(UUID.randomUUID());
    }

    public static AccountId of(String value) {
        return new AccountId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
