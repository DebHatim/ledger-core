package dev.hatimdebboun.ledgercore.ledger.infrastructure.locks;

import dev.hatimdebboun.ledgercore.ledger.application.AccountLocks;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/** Chooses between real Redis locks and no locks, depending on {@code ledger.locks.enabled}. */
@Configuration
class LocksConfiguration {

    @Bean(destroyMethod = "shutdown")
    @ConditionalOnProperty(name = "ledger.locks.enabled", havingValue = "true", matchIfMissing = true)
    RedissonClient redissonClient(
            @Value("${spring.data.redis.host:localhost}") String host,
            @Value("${spring.data.redis.port:6379}") int port,
            @Value("${ledger.locks.redis-timeout-ms:1000}") int timeoutMs) {
        Config config = new Config();
        // Doesn't connect at startup
        config.setLazyInitialization(true);
        config.useSingleServer()
                .setAddress("redis://" + host + ":" + port)
                .setConnectTimeout(timeoutMs)
                .setTimeout(timeoutMs)
                .setRetryAttempts(1);
        return Redisson.create(config);
    }

    @Bean
    @ConditionalOnProperty(name = "ledger.locks.enabled", havingValue = "true", matchIfMissing = true)
    CircuitBreaker redisLocksCircuitBreaker(
            @Value("${ledger.locks.breaker-open-ms:30000}") long openMs) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(5)
                .minimumNumberOfCalls(3)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofMillis(openMs))
                .permittedNumberOfCallsInHalfOpenState(1)
                .build();
        return CircuitBreaker.of("redis-locks", config);
    }

    @Bean
    @ConditionalOnProperty(name = "ledger.locks.enabled", havingValue = "true", matchIfMissing = true)
    AccountLocks redisAccountLocks(
            RedissonClient redisson, CircuitBreaker redisLocksCircuitBreaker,
            @Value("${ledger.locks.wait-timeout-ms:2000}") long waitTimeoutMs,
            @Value("${ledger.locks.lease-ms:10000}") long leaseMs) {
        return new RedisAccountLocks(redisson, redisLocksCircuitBreaker, waitTimeoutMs, leaseMs);
    }

    @Bean
    @ConditionalOnProperty(name = "ledger.locks.enabled", havingValue = "false")
    AccountLocks noAccountLocks() {
        return new NoAccountLocks();
    }
}
