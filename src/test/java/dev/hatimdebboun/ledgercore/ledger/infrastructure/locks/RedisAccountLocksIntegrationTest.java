package dev.hatimdebboun.ledgercore.ledger.infrastructure.locks;

import dev.hatimdebboun.ledgercore.shared.AccountId;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Runs the Redis account locks against a real Redis started by Testcontainers. */
@Testcontainers
class RedisAccountLocksIntegrationTest {

    @Container
    static GenericContainer<?> redis = new GenericContainer<>("redis:7").withExposedPorts(6379);

    private static RedissonClient redisson;
    private static RedisAccountLocks locks;

    @BeforeAll
    static void connect() {
        Config config = new Config();
        config.useSingleServer().setAddress("redis://" + redis.getHost() + ":" + redis.getMappedPort(6379));
        redisson = Redisson.create(config);
        locks = new RedisAccountLocks(redisson, CircuitBreaker.of("test", CircuitBreakerConfig.ofDefaults()),
                5_000, 10_000);
    }

    @AfterAll
    static void disconnect() {
        redisson.shutdown();
    }

    @Test
    void aSecondCallWaitsUntilTheFirstOneReleasesTheLock() throws Exception {
        AccountId account = AccountId.newId();
        List<String> events = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch firstInside = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        Future<?> first = executor.submit(() -> locks.withLocks(List.of(account), () -> {
            events.add("first-start");
            firstInside.countDown();
            sleep(500);
            events.add("first-end");
            return null;
        }));
        firstInside.await();
        Future<?> second = executor.submit(() -> locks.withLocks(List.of(account), () -> {
            events.add("second-start");
            return null;
        }));
        first.get(10, TimeUnit.SECONDS);
        second.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(events).containsExactly("first-start", "first-end", "second-start");
    }

    @Test
    void locksOnDifferentAccountsDoNotBlockEachOther() throws Exception {
        AccountId busy = AccountId.newId();
        AccountId other = AccountId.newId();
        CountDownLatch firstInside = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        Future<?> first = executor.submit(() -> locks.withLocks(List.of(busy), () -> {
            firstInside.countDown();
            await(releaseFirst);
            return null;
        }));
        firstInside.await();

        // While the first account stays locked, the second one must be free
        Future<String> second = executor.submit(
                () -> locks.withLocks(List.of(other), () -> "done"));
        assertThat(second.get(3, TimeUnit.SECONDS)).isEqualTo("done");

        releaseFirst.countDown();
        first.get(10, TimeUnit.SECONDS);
        executor.shutdown();
    }

    @Test
    void oppositeOrdersDoNotDeadlockAndTheCriticalSectionIsExclusive() throws Exception {
        // Two accounts, a shared counter and an array so the lambda can modify it
        AccountId a = AccountId.newId();
        AccountId b = AccountId.newId();
        int[] counter = {0};

        // Thread pool is 2 to run both tasks at the same time
        ExecutorService executor = Executors.newFixedThreadPool(2);

        // One thread asks for a and b and the other for b and a so we lock orders by ID to avoid deadlocks
        Future<?> forward = executor.submit(() -> repeat(50, () -> locks.withLocks(List.of(a, b), () -> {
            counter[0]++; // Only one thread should be in here at a time
            return null;
        })));
        Future<?> backward = executor.submit(() -> repeat(50, () -> locks.withLocks(List.of(b, a), () -> {
            counter[0]++;
            return null;
        })));

        // Wait for both to finish
        forward.get(30, TimeUnit.SECONDS);
        backward.get(30, TimeUnit.SECONDS);
        executor.shutdown();

        // If both incremented at once, updates would be lost and the total would likely be under 100
        assertThat(counter[0]).isEqualTo(100);
    }

    private static void repeat(int times, Runnable action) {
        for (int i = 0; i < times; i++) {
            action.run();
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
