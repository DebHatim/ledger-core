package dev.hatimdebboun.ledgercore.accounts.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** JPA mapping of one row of the {@code account_balance} table. */
@Entity
@Table(name = "account_balance")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class AccountBalanceRecord {

    @Id
    @Column(name = "account_id")
    private UUID accountId;

    @Column(nullable = false)
    private String currency;

    @Column(name = "available_amount", nullable = false)
    private BigDecimal availableAmount;

    @Column(name = "reserved_amount", nullable = false)
    private BigDecimal reservedAmount;

    @Column(name = "last_version", nullable = false)
    private int lastVersion;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    AccountBalanceRecord(UUID accountId, String currency, BigDecimal availableAmount,
                         BigDecimal reservedAmount, int lastVersion, Instant updatedAt) {
        this.accountId = accountId;
        this.currency = currency;
        this.availableAmount = availableAmount;
        this.reservedAmount = reservedAmount;
        this.lastVersion = lastVersion;
        this.updatedAt = updatedAt;
    }
}
