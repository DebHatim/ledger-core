package dev.hatimdebboun.ledgercore.shared;

import java.util.Objects;
import java.util.UUID;

/** Unique identifier of a transfer between two accounts. */
public record TransferId (UUID value) {

    public TransferId {
        Objects.requireNonNull(value, "TransferId value cannot be null");
    }

    public static TransferId newId() {
        return new TransferId(UUID.randomUUID());
    }

    public static TransferId of(String value) {
        return new TransferId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
