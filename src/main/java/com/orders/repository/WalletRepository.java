package com.orders.repository;

import com.orders.entity.WalletEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Spring Data JPA repository for the MySQL table {@code wallets}. Used only by {@code WalletService}.
 */
@Repository
public interface WalletRepository extends JpaRepository<WalletEntity, Long> {

    /** The user's wallet; at most one exists while {@code uk_wallets_user_id} is in place. */
    Optional<WalletEntity> findByUserId(Long userId);

    /**
     * Subtracts {@code amount} only if the wallet is still at {@code expectedVersion} and has at least
     * {@code amount}; bumps the version. Returns the number of rows changed: 1 on success, 0 if the version
     * moved on or the balance is too low.
     */
    @Modifying
    @Query("update WalletEntity w set w.balance = w.balance - :amount, w.version = w.version + 1, "
            + "w.updatedAt = :now where w.id = :id and w.version = :expectedVersion and w.balance >= :amount")
    int debitIfVersionMatches(@Param("id") Long id, @Param("expectedVersion") Long expectedVersion,
                              @Param("amount") BigDecimal amount, @Param("now") LocalDateTime now);

    /**
     * Adds {@code amount} only if the wallet is still at {@code expectedVersion}; bumps the version.
     * Returns 1 on success, 0 if the version moved on.
     */
    @Modifying
    @Query("update WalletEntity w set w.balance = w.balance + :amount, w.version = w.version + 1, "
            + "w.updatedAt = :now where w.id = :id and w.version = :expectedVersion")
    int creditIfVersionMatches(@Param("id") Long id, @Param("expectedVersion") Long expectedVersion,
                               @Param("amount") BigDecimal amount, @Param("now") LocalDateTime now);
}
