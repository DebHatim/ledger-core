package dev.hatimdebboun.ledgercore.accounts.application;

import dev.hatimdebboun.ledgercore.accounts.domain.AccountBalance;
import dev.hatimdebboun.ledgercore.accounts.domain.ApplyResult;
import dev.hatimdebboun.ledgercore.accounts.domain.BalanceChange;
import dev.hatimdebboun.ledgercore.accounts.domain.VersionGapException;
import dev.hatimdebboun.ledgercore.shared.AccountId;

import java.util.Optional;

/** Updates the read model with one change coming from the ledger. */
public class ProjectBalanceHandler {

    private final AccountBalanceRepository balances;

    public ProjectBalanceHandler(AccountBalanceRepository balances) {
        this.balances = balances;
    }

    /**
     * @throws VersionGapException if earlier versions of the account are missing
     */
    public void handle(AccountId accountId, int version, BalanceChange change) {
        Optional<AccountBalance> existing = balances.find(accountId);
        if (existing.isEmpty()) {
            if (version == 1 && change instanceof BalanceChange.Opened opened) {
                balances.save(AccountBalance.open(accountId, opened));
                return;
            }
            // We never saw this account being opened so the change cannot be applied safely
            throw new VersionGapException(accountId, 1, version);
        }
        AccountBalance balance = existing.get();
        if (balance.apply(version, change) == ApplyResult.APPLIED) {
            balances.save(balance);
        }
    }
}
