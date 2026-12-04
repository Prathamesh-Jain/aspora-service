package com.orders.service;

import com.orders.entity.TransactionEntity;
import com.orders.entity.enums.Currency;
import com.orders.entity.enums.TransactionFailureCode;
import com.orders.entity.enums.TransactionStatus;
import com.orders.entity.enums.TransactionType;
import com.orders.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

/**
 * Business logic for the {@code transactions} table; the only class that uses {@link TransactionRepository}.
 * Owns the status lifecycle: PENDING then COMPLETED or FAILED, both final.
 */
@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;

    public TransactionService(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    @Transactional(readOnly = true)
    public Optional<TransactionEntity> findByIdempotencyKey(String idempotencyKey) {
        return transactionRepository.findByIdempotencyKey(idempotencyKey);
    }

    /**
     * @throws IllegalStateException if no transaction has this id (callers only pass ids they created)
     */
    @Transactional(readOnly = true)
    public TransactionEntity getById(Long transactionId) {
        return transactionRepository.findById(transactionId)
                .orElseThrow(() -> new IllegalStateException("Transaction not found: " + transactionId));
    }

    /**
     * Inserts a PENDING transfer and flushes immediately, so a duplicate {@code idempotencyKey} fails here with
     * {@link org.springframework.dao.DataIntegrityViolationException}.
     */
    @Transactional
    public TransactionEntity createPendingTransfer(String idempotencyKey, Long fromWalletId, Long toWalletId,
                                                   BigDecimal amount, Currency currency, String description) {
        TransactionEntity txn = new TransactionEntity(idempotencyKey, TransactionType.TRANSFER, fromWalletId,
                toWalletId, amount.setScale(2, RoundingMode.HALF_EVEN), currency, description);
        return transactionRepository.saveAndFlush(txn);
    }

    /** Moves a PENDING transaction to COMPLETED. */
    @Transactional
    public TransactionEntity markCompleted(Long transactionId) {
        TransactionEntity txn = getPending(transactionId);
        txn.setStatus(TransactionStatus.COMPLETED);
        txn.setCompletedAt(LocalDateTime.now(ZoneOffset.UTC));
        return transactionRepository.saveAndFlush(txn);
    }

    /** Moves a PENDING transaction to FAILED with a machine-readable code and a human-readable reason. */
    @Transactional
    public TransactionEntity markFailed(Long transactionId, TransactionFailureCode failureCode, String failureReason) {
        TransactionEntity txn = getPending(transactionId);
        txn.setStatus(TransactionStatus.FAILED);
        txn.setFailureCode(failureCode);
        txn.setFailureReason(failureReason);
        txn.setCompletedAt(LocalDateTime.now(ZoneOffset.UTC));
        return transactionRepository.saveAndFlush(txn);
    }

    private TransactionEntity getPending(Long transactionId) {
        TransactionEntity txn = getById(transactionId);
        if (txn.getStatus() != TransactionStatus.PENDING) {
            throw new IllegalStateException("Transaction " + transactionId + " is " + txn.getStatus()
                    + "; only PENDING transactions can change status");
        }
        return txn;
    }
}
