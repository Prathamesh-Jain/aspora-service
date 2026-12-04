package com.orders.entity;

import com.orders.entity.enums.Currency;
import com.orders.entity.enums.WalletStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Objects;

/**
 * JPA entity for one row of the MySQL table {@code wallets}
 * (schema: {@code src/main/resources/db/migration.sql}).
 * <p>
 * One wallet per user for now (unique {@code user_id}). The user is referenced by id, not by a JPA
 * association, so the wallet's data is read only through its own service.
 */
@Getter
@Setter
@Entity
@Table(name = WalletEntity.TABLE_NAME)
public class WalletEntity {

    public static final String TABLE_NAME = "wallets";

    /** Column names. */
    public static final String COLUMN_ID = "id";
    public static final String COLUMN_USER_ID = "user_id";
    public static final String COLUMN_BALANCE = "balance";
    public static final String COLUMN_CURRENCY = "currency";
    public static final String COLUMN_STATUS = "status";
    public static final String COLUMN_VERSION = "version";
    public static final String COLUMN_CREATED_AT = "created_at";
    public static final String COLUMN_UPDATED_AT = "updated_at";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private Long id;

    /** Owning user ({@code users.id}). */
    @Column(name = COLUMN_USER_ID, nullable = false, updatable = false, unique = true)
    private Long userId;

    /** Current balance, DECIMAL(19,2); never negative (DB CHECK constraint). */
    @Column(name = COLUMN_BALANCE, nullable = false, precision = 19, scale = 2)
    private BigDecimal balance = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_EVEN);

    @Enumerated(EnumType.STRING)
    @Column(name = COLUMN_CURRENCY, nullable = false, length = 3)
    private Currency currency = Currency.INR;

    @Enumerated(EnumType.STRING)
    @Column(name = COLUMN_STATUS, nullable = false, length = 20)
    private WalletStatus status = WalletStatus.ACTIVE;

    /** Optimistic-lock version, a safety net next to the pessimistic lock taken for balance updates. */
    @Version
    @Column(name = COLUMN_VERSION, nullable = false)
    private Long version;

    @Column(name = COLUMN_CREATED_AT, nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = COLUMN_UPDATED_AT, nullable = false)
    private LocalDateTime updatedAt;

    public WalletEntity() {
    }

    public WalletEntity(Long userId, Currency currency) {
        this.userId = userId;
        this.currency = currency;
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        createdAt = now;
        updatedAt = now;
        roundBalance();
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now(ZoneOffset.UTC);
        roundBalance();
    }

    /** Guarantees the stored balance is always 2 decimal places, HALF_EVEN. */
    private void roundBalance() {
        if (balance != null) {
            balance = balance.setScale(2, RoundingMode.HALF_EVEN);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof WalletEntity that)) {
            return false;
        }
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "WalletEntity{id=" + id + ", userId=" + userId + ", balance=" + balance + ", currency=" + currency
                + ", status=" + status + ", version=" + version + "}";
    }
}
