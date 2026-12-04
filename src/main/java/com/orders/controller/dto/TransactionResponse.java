package com.orders.controller.dto;

import com.orders.entity.TransactionEntity;
import com.orders.entity.enums.Currency;
import com.orders.entity.enums.TransactionFailureCode;
import com.orders.entity.enums.TransactionStatus;
import com.orders.entity.enums.TransactionType;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * A transaction as returned by the HTTP API. Timestamps are UTC.
 */
@Getter
@Setter
public class TransactionResponse {

    private Long id;
    private String idempotencyKey;
    private TransactionType transactionType;
    private Long fromWalletId;
    private Long toWalletId;
    private BigDecimal amount;
    private Currency currency;
    private TransactionStatus status;
    private String description;
    private TransactionFailureCode failureCode;
    private String failureReason;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public TransactionResponse() {
    }

    public static TransactionResponse from(TransactionEntity txn) {
        TransactionResponse response = new TransactionResponse();
        response.setId(txn.getId());
        response.setIdempotencyKey(txn.getIdempotencyKey());
        response.setTransactionType(txn.getTransactionType());
        response.setFromWalletId(txn.getFromWalletId());
        response.setToWalletId(txn.getToWalletId());
        response.setAmount(txn.getAmount().setScale(2, RoundingMode.HALF_EVEN));
        response.setCurrency(txn.getCurrency());
        response.setStatus(txn.getStatus());
        response.setDescription(txn.getDescription());
        response.setFailureCode(txn.getFailureCode());
        response.setFailureReason(txn.getFailureReason());
        response.setCompletedAt(txn.getCompletedAt());
        response.setCreatedAt(txn.getCreatedAt());
        response.setUpdatedAt(txn.getUpdatedAt());
        return response;
    }
}
