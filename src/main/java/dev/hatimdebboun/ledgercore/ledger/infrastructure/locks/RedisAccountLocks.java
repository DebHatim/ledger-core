package dev.hatimdebboun.ledgercore.ledger.infrastructure.locks;

import dev.hatimdebboun.ledgercore.ledger.application.AccountLocks;
import dev.hatimdebboun.ledgercore.shared.AccountId;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * {@link AccountLocks} backed by Redis (Redisson).
 *
 * <p>Locks are an optimization and not a guarantee because if Redis fails or it's too slow, the work
 * runs without locks and the optimistic concurrency check of the event store protects the money.
 */
@Slf4j
class RedisAccountLocks implements AccountLocks {

    private static final String LOCK_PREFIX = "ledger:account-lock:";

    private final RedissonClient redisson;
    private final CircuitBreaker circuitBreaker;
    private final long waitTimeoutMs;
    private final long leaseMs;

    RedisAccountLocks(RedissonClient redisson, CircuitBreaker circuitBreaker,
                      long waitTimeoutMs, long leaseMs) {
        this.redisson = redisson;
        this.circuitBreaker = circuitBreaker;
        this.waitTimeoutMs = waitTimeoutMs;
        this.leaseMs = leaseMs;
    }

    @Override
    public <T> T withLocks(Collection<AccountId> accounts, Supplier<T> work) {
        List<RLock> held = acquireAll(accounts);
        try {
            return work.get();
        } finally {
            releaseAll(held);
        }
    }

    private List<RLock> acquireAll(Collection<AccountId> accounts) {
        // Same order (with ID), so two operations can never wait for each other
        List<AccountId> ordered = accounts.stream()
                .distinct()
                .sorted(Comparator.comparing(AccountId::value))
                .toList();
        List<RLock> held = new ArrayList<>();
        for (AccountId account : ordered) {
            RLock lock = redisson.getLock(LOCK_PREFIX + account);
            if (!tryAcquire(lock, account)) {
                // Doesn't keep a partial set of locks
                releaseAll(held);
                return List.of();
            }
            held.add(lock);
        }
        return held;
    }

    private boolean tryAcquire(RLock lock, AccountId account) {
        try {
            // A timeout waiting for a busy lock returns false and it's not a Redis failure
            boolean acquired = circuitBreaker.executeCheckedSupplier(
                    () -> lock.tryLock(waitTimeoutMs, leaseMs, TimeUnit.MILLISECONDS));
            if (!acquired) {
                log.warn("Could not lock account {} within {} ms, continuing without lock",
                        account, waitTimeoutMs);
            }
            return acquired;
        } catch (CallNotPermittedException e) {
            // With circuit open Redis keeps failing, no more trying
            log.debug("Redis locks are paused by the circuit breaker, continuing without lock");
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Throwable e) {
            log.warn("Redis lock for account {} failed ({}), continuing without lock",
                    account, e.toString());
            return false;
        }
    }

    private void releaseAll(List<RLock> held) {
        for (int i = held.size() - 1; i >= 0; i--) {
            RLock lock = held.get(i);
            try {
                if (lock.isHeldByCurrentThread()) {
                    lock.unlock();
                }
            } catch (RuntimeException e) {
                log.warn("Could not release lock {} ({}), it will expire by itself",
                        lock.getName(), e.toString());
            }
        }
    }
}
