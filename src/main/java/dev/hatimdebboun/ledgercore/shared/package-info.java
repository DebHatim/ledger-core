/**
 * Shared kernel
 *
 * <p>Immutable value objects used by every bounded context. They contain no
 *    business rules and no framework dependencies. Bounded contexts depend on this
 *    package, but this package must never depend on any bounded context.
 */
package dev.hatimdebboun.ledgercore.shared;