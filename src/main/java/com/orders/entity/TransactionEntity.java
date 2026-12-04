package com.orders.entity;

import com.orders.entity.enums.Currency;
import com.orders.entity.enums.TransactionFailureCode;
import com.orders.entity.enums.TransactionStatus;
import com.orders.entity.enums.TransactionType;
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
 * JPA entity for one row of the MySQL table {@code transactions}
 * (schema: {@code src/main/resources/db/migration.sql}).
 * <p>
 * Which wallet ids are set depends on {@link TransactionType}:
 * TRANSFER = from + to, DEPOSIT = to only, WITHDRAWAL = from only.
 * Status lifecycle: PENDING then COMPLETED or FAILED.
 */
@Getter
@Setter
@Entity
@Table(name = TransactionEntity.TABLE_NAME)
public class TransactionEntity {

    public static final String TABLE_NAME = "transactions";

    /** Column names. */
    public static final String COLUMN_ID = "id";
    public static final String COLUMN_IDEMPOTENCY_KEY = "idempotency_key";
    public static final String COLUMN_TRANSACTION_TYPE = "transaction_type";
    public static final String COLUMN_FROM_WALLET_ID = "from_wallet_id";
    public static final String COLUMN_TO_WALLET_ID = "to_wallet_id";
    public static final String COLUMN_AMOUNT = "amount";
    public static final String COLUMN_CURRENCY = "currency";
    public static final String COLUMN_STATUS = "status";
    public static final String COLUMN_DESCRIPTION = "description";
    public static final String COLUMN_FAILURE_CODE = "failure_code";
    public static final String COLUMN_FAILURE_REASON = "failure_reason";
    public static final String COLUMN_EXTERNAL_REFERENCE = "external_reference";
    public static final String COLUMN_VERSION = "version";
    public static final String COLUMN_COMPLETED_AT = "completed_at";
    public static final String COLUMN_CREATED_AT = "created_at";
    public static final String COLUMN_UPDATED_AT = "updated_at";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private Long id;

    /** Client-supplied key; unique, so a retried request maps to the same transaction. */
    @Column(name = COLUMN_IDEMPOTENCY_KEY, nullable = false, updatable = false, unique = true, length = 64)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = COLUMN_TRANSACTION_TYPE, nullable = false, updatable = false, length = 20)
    private TransactionType transactionType;

    /** Debited wallet; null for DEPOSIT. */
    @Column(name = COLUMN_FROM_WALLET_ID, updatable = false)
    private Long fromWalletId;

    /** Credited wallet; null for WITHDRAWAL. */
    @Column(name = COLUMN_TO_WALLET_ID, updatable = false)
    private Long toWalletId;

    /** Amount moved, DECIMAL(19,2), always positive. */
    @Column(name = COLUMN_AMOUNT, nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = COLUMN_CURRENCY, nullable = false, updatable = false, length = 3)
    private Currency currency = Currency.INR;

    @Enumerated(EnumType.STRING)
    @Column(name = COLUMN_STATUS, nullable = false, length = 20)
    private TransactionStatus status = TransactionStatus.PENDING;

    /** Optional note from the user, e.g. "rent". */
    @Column(name = COLUMN_DESCRIPTION)
    private String description;

    /** Set only when status is FAILED. */
    @Enumerated(EnumType.STRING)
    @Column(name = COLUMN_FAILURE_CODE, length = 50)
    private TransactionFailureCode failureCode;

    /** Human-readable failure detail; set only when status is FAILED. */
    @Column(name = COLUMN_FAILURE_REASON)
    private String failureReason;

    /** Reference in an external system (ATM, branch, bank) for future cash transactions. */
    @Column(name = COLUMN_EXTERNAL_REFERENCE, length = 100)
    private String externalReference;

    /** Optimistic-lock version; stops two processes from both finalising the same PENDING transaction. */
    @Version
    @Column(name = COLUMN_VERSION, nullable = false)
    private Long version;

    /** When the transaction reached a final status (COMPLETED or FAILED), in UTC. */
    @Column(name = COLUMN_COMPLETED_AT)
    private LocalDateTime completedAt;

    @Column(name = COLUMN_CREATED_AT, nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = COLUMN_UPDATED_AT, nullable = false)
    private LocalDateTime updatedAt;

    public TransactionEntity() {
    }

    public TransactionEntity(String idempotencyKey, TransactionType transactionType, Long fromWalletId,
                             Long toWalletId, BigDecimal amount, Currency currency, String description) {
        this.idempotencyKey = idempotencyKey;
        this.transactionType = transactionType;
        this.fromWalletId = fromWalletId;
        this.toWalletId = toWalletId;
        this.amount = amount;
        this.currency = currency;
        this.description = description;
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        createdAt = now;
        updatedAt = now;
        if (amount != null) {
            amount = amount.setScale(2, RoundingMode.HALF_EVEN);
        }
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now(ZoneOffset.UTC);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TransactionEntity that)) {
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
        return "TransactionEntity{id=" + id + ", idempotencyKey='" + idempotencyKey + "', type=" + transactionType
                + ", fromWalletId=" + fromWalletId + ", toWalletId=" + toWalletId + ", amount=" + amount
                + ", currency=" + currency + ", status=" + status + ", failureCode=" + failureCode + "}";
    }
}
