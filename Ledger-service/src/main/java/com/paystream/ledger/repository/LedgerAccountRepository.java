
package com.paystream.ledger.repository;

import com.paystream.ledger.model.AccountType;
import com.paystream.ledger.model.LedgerAccount;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface LedgerAccountRepository extends JpaRepository<LedgerAccount, Long> {

    Optional<LedgerAccount> findByOwnerIdAndAccountType(
            Long ownerId,
            AccountType accountType);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT account
            FROM LedgerAccount account
            WHERE account.ownerId = :ownerId
              AND account.accountType = :accountType
            """)
    Optional<LedgerAccount> findByOwnerIdAndAccountTypeForUpdate(
            @Param("ownerId") Long ownerId,
            @Param("accountType") AccountType accountType);
}
