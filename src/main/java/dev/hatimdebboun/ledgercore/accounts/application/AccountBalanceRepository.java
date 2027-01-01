package dev.hatimdebboun.ledgercore.accounts.application;

import dev.hatimdebboun.ledgercore.accounts.domain.AccountBalance;
import dev.hatimdebboun.ledgercore.shared.AccountId;

import java.util.Optional;

/** Port to store and read the balances of the read model. */
public interface AccountBalanceRepository {

    Optional<AccountBalance> find(AccountId accountId);

    void save(AccountBalance balance);
}
