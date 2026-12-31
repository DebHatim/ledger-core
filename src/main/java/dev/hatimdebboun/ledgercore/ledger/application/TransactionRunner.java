package dev.hatimdebboun.ledgercore.ledger.application;

import java.util.function.Supplier;

/**
 * Port to run a piece of work in a single database transaction. A runtime exception
 * rolls everything back and a normal return commits.
 */
public interface TransactionRunner {

    <T> T execute(Supplier<T> work);
}
