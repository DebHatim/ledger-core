package dev.hatimdebboun.ledgercore.accounts.infrastructure;

import dev.hatimdebboun.ledgercore.accounts.application.AccountBalanceRepository;
import dev.hatimdebboun.ledgercore.accounts.domain.AccountBalance;
import dev.hatimdebboun.ledgercore.shared.AccountId;
import dev.hatimdebboun.ledgercore.shared.Money;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Currency;
import java.util.Optional;

/** {@link AccountBalanceRepository} adapter backed by the {@code account_balance} table. */
@Component
class JpaAccountBalanceRepository implements AccountBalanceRepository {

    private final AccountBalanceRecordRepository repository;

    JpaAccountBalanceRepository(AccountBalanceRecordRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AccountBalance> find(AccountId accountId) {
        return repository.findById(accountId.value()).map(this::toDomain);
    }

    @Override
    @Transactional
    public void save(AccountBalance balance) {
        repository.save(toRecord(balance));
    }

    private AccountBalance toDomain(AccountBalanceRecord record) {
        Currency currency = Currency.getInstance(record.getCurrency());
        return AccountBalance.restore(
                new AccountId(record.getAccountId()),
                currency,
                new Money(record.getAvailableAmount(), currency),
                new Money(record.getReservedAmount(), currency),
                record.getLastVersion());
    }

    private AccountBalanceRecord toRecord(AccountBalance balance) {
        return new AccountBalanceRecord(
                balance.accountId().value(),
                balance.currency().getCurrencyCode(),
                balance.available().amount(),
                balance.reserved().amount(),
                balance.lastVersion(),
                // Metadata of the view
                Instant.now());
    }
}
