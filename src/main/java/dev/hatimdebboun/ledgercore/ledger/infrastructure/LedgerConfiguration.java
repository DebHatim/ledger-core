package dev.hatimdebboun.ledgercore.ledger.infrastructure;

import dev.hatimdebboun.ledgercore.ledger.application.AccountRepository;
import dev.hatimdebboun.ledgercore.ledger.application.DepositFundsHandler;
import dev.hatimdebboun.ledgercore.ledger.application.EventStore;
import dev.hatimdebboun.ledgercore.ledger.application.FraudScreening;
import dev.hatimdebboun.ledgercore.ledger.application.OpenAccountHandler;
import dev.hatimdebboun.ledgercore.ledger.application.TransactionRunner;
import dev.hatimdebboun.ledgercore.ledger.application.TransferFundsHandler;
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

    @Bean
    OpenAccountHandler openAccountHandler(AccountRepository accounts, Clock clock) {
        return new OpenAccountHandler(accounts, clock);
    }

    @Bean
    DepositFundsHandler depositFundsHandler(AccountRepository accounts) {
        return new DepositFundsHandler(accounts);
    }

    @Bean
    TransferFundsHandler transferFundsHandler(AccountRepository accounts,
                                              FraudScreening fraudScreening,
                                              TransactionRunner transactions, Clock clock) {
        return new TransferFundsHandler(accounts, fraudScreening, transactions, clock);
    }
}
