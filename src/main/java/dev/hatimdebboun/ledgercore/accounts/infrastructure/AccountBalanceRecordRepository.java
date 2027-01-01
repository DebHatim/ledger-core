package dev.hatimdebboun.ledgercore.accounts.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

interface AccountBalanceRecordRepository extends JpaRepository<AccountBalanceRecord, UUID> {
}
