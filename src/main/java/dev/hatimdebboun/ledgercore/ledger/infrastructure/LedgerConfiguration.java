package dev.hatimdebboun.ledgercore.ledger.infrastructure;

import dev.hatimdebboun.ledgercore.ledger.application.AccountRepository;
import dev.hatimdebboun.ledgercore.ledger.application.EventStore;
import dev.hatimdebboun.ledgercore.ledger.domain.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Wires the framework-free application classes of the ledger context as Spring beans. */
@Configuration
class LedgerConfiguration {

    @Bean
    AccountRepository accountRepository(EventStore eventStore, Clock clock) {
        return new AccountRepository(eventStore, clock);
    }
}
