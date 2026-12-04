package com.orders.service;

import com.orders.common.ApiException;
import com.orders.common.ResponseCodeEnum;
import com.orders.config.TransactionLimitProperties;
import com.orders.controller.dto.TransferRequest;
import com.orders.entity.TransactionEntity;
import com.orders.entity.WalletEntity;
import com.orders.entity.enums.TransactionFailureCode;
import com.orders.entity.enums.TransactionStatus;
import com.orders.entity.enums.WalletStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Runs money movements across the {@code transactions} and {@code wallets} tables, through
 * {@link TransactionService} and {@link WalletService}.
 * <p>
 * Transfer flow:
 * <ol>
 *   <li>Validate the request (fields, different users, positive amount, both wallets exist). Nothing is stored
 *       if this fails.</li>
 *   <li>Insert the transaction as PENDING (committed on its own, so the attempt is recorded).</li>
 *   <li>In one database transaction: re-read both wallets, check wallet status, currency, the transfer limit and
 *       the sender's balance. If a check fails, mark the transaction FAILED. Otherwise debit and credit the
 *       wallets with version-checked updates and mark the transaction COMPLETED; all of it commits together.</li>
 *   <li>If a wallet changed between read and update (optimistic conflict) or MySQL aborts the unit as a deadlock
 *       victim, the unit rolls back and is retried after a short random back-off; after {@value #MAX_ATTEMPTS}
 *       conflicting attempts the transaction is marked FAILED.</li>
 * </ol>
 */
@Service
public class TransactionManagementService {

    private static final Logger log = LoggerFactory.getLogger(TransactionManagementService.class);

    /** Attempts of a step before giving up on optimistic conflicts / deadlocks. */
    static final int MAX_ATTEMPTS = 3;
    /** Upper bound of the random pause between attempts, so competing transfers don't retry in lock-step. */
    static final int MAX_BACKOFF_MILLIS = 50;
    static final int IDEMPOTENCY_KEY_MAX_LENGTH = 64;
    static final int DESCRIPTION_MAX_LENGTH = 255;

    private final TransactionService transactionService;
    private final WalletService walletService;
    private final TransactionLimitProperties limits;
    private final TransactionTemplate transactionTemplate;

    public TransactionManagementService(TransactionService transactionService, WalletService walletService,
                                        TransactionLimitProperties limits,
                                        PlatformTransactionManager transactionManager) {
        this.transactionService = transactionService;
        this.walletService = walletService;
        this.limits = limits;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /**
     * Moves {@code amount} from {@code fromUserId}'s wallet to {@code toUserId}'s wallet.
     * <p>
     * Idempotent per {@code idempotencyKey}: a repeated request returns the stored outcome (the COMPLETED
     * transaction, or the same error for a FAILED one) without moving money again.
     * <p>
     * Runs with {@link Propagation#NEVER} because each step needs its own database transaction: the PENDING
     * row must survive a failed transfer, and a duplicate-key insert or an optimistic conflict leaves its
     * transaction unusable.
     *
     * @return the COMPLETED transaction
     * @throws ApiException INVALID_REQUEST or WALLET_NOT_FOUND (nothing stored); IDEMPOTENCY_KEY_REUSED or
     *                      TRANSACTION_IN_PROGRESS for a key already in use; INSUFFICIENT_BALANCE,
     *                      TRANSACTION_LIMIT_EXCEEDED, WALLET_NOT_ACTIVE, CURRENCY_MISMATCH or
     *                      TRANSACTION_CONFLICT when the transaction was marked FAILED
     */
    @Transactional(propagation = Propagation.NEVER)
    public TransactionEntity transferAmount(TransferRequest request) {
        validateTransferRequest(request);

        BigDecimal amount = request.getAmount().setScale(2, RoundingMode.HALF_EVEN);
        WalletEntity fromWallet = walletService.getWalletByUserId(request.getFromUserId());
        WalletEntity toWallet = walletService.getWalletByUserId(request.getToUserId());

        TransactionEntity existing = transactionService.findByIdempotencyKey(request.getIdempotencyKey()).orElse(null);
        if (existing != null) {
            return replay(existing, fromWallet, toWallet, amount, request);
        }

        TransactionEntity pending;
        try {
            pending = insertPending(request, fromWallet, toWallet, amount);
        } catch (DataIntegrityViolationException e) {
            // A concurrent request with the same idempotency key inserted first.
            TransactionEntity winner = transactionService.findByIdempotencyKey(request.getIdempotencyKey())
                    .orElseThrow(() -> e);
            return replay(winner, fromWallet, toWallet, amount, request);
        }

        TransactionEntity result = process(pending.getId());
        if (result.getStatus() == TransactionStatus.FAILED) {
            throw failureToException(result);
        }
        return result;
    }

    /**
     * Inserts the PENDING row. The insert's foreign-key checks take shared locks on both wallets, so it can be
     * picked as a deadlock victim against a running transfer; that is transient, so it is retried.
     */
    private TransactionEntity insertPending(TransferRequest request, WalletEntity fromWallet, WalletEntity toWallet,
                                            BigDecimal amount) {
        for (int attempt = 1; ; attempt++) {
            try {
                return transactionService.createPendingTransfer(request.getIdempotencyKey(), fromWallet.getId(),
                        toWallet.getId(), amount, request.getCurrency(), request.getDescription());
            } catch (ConcurrencyFailureException e) {
                if (attempt == MAX_ATTEMPTS) {
                    throw e;
                }
                log.info("Insert of transaction {} lost a lock race (attempt {}/{}): {}",
                        request.getIdempotencyKey(), attempt, MAX_ATTEMPTS, e.getMessage());
                backOff();
            }
        }
    }

    /** Validates a transfer request without side effects: fields first, then that both users have a wallet. */
    void validateTransferRequest(TransferRequest request) {
        if (request == null) {
            throw invalid("Request body is required");
        }
        requirePositiveId(request.getFromUserId(), "fromUserId");
        requirePositiveId(request.getToUserId(), "toUserId");
        if (request.getFromUserId().equals(request.getToUserId())) {
            throw invalid("fromUserId and toUserId must be different");
        }
        if (request.getAmount() == null) {
            throw invalid("amount is required");
        }
        if (request.getAmount().setScale(2, RoundingMode.HALF_EVEN).compareTo(BigDecimal.ZERO) <= 0) {
            throw invalid("amount must be greater than zero");
        }
        if (request.getCurrency() == null) {
            throw invalid("currency is required");
        }
        String key = request.getIdempotencyKey();
        if (key == null || key.isBlank()) {
            throw invalid("idempotencyKey is required");
        }
        if (key.length() > IDEMPOTENCY_KEY_MAX_LENGTH) {
            throw invalid("idempotencyKey must be at most " + IDEMPOTENCY_KEY_MAX_LENGTH + " characters");
        }
        if (request.getDescription() != null && request.getDescription().length() > DESCRIPTION_MAX_LENGTH) {
            throw invalid("description must be at most " + DESCRIPTION_MAX_LENGTH + " characters");
        }

        walletService.getWalletByUserId(request.getFromUserId());
        walletService.getWalletByUserId(request.getToUserId());
    }

    /**
     * Runs the check-and-move unit, retrying on optimistic conflicts and deadlocks; returns the transaction in a
     * final status.
     */
    private TransactionEntity process(Long transactionId) {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                return transactionTemplate.execute(status -> processOnce(transactionId));
            } catch (ConcurrencyFailureException e) {
                log.info("Transaction {} hit a concurrent wallet update (attempt {}/{}): {}",
                        transactionId, attempt, MAX_ATTEMPTS, e.getMessage());
                if (attempt < MAX_ATTEMPTS) {
                    backOff();
                }
            } catch (RuntimeException e) {
                log.error("Transaction {} failed unexpectedly", transactionId, e);
                markFailedQuietly(transactionId, TransactionFailureCode.SYSTEM_ERROR, "Unexpected error");
                throw e;
            }
        }
        return transactionService.markFailed(transactionId, TransactionFailureCode.CONCURRENT_UPDATE,
                "Wallets kept changing during the transfer; retry with a new idempotencyKey");
    }

    /**
     * One attempt, inside a single database transaction: re-read both wallets, run the balance checks, then
     * either mark FAILED, or debit + credit (version-checked) and mark COMPLETED.
     */
    private TransactionEntity processOnce(Long transactionId) {
        TransactionEntity txn = transactionService.getById(transactionId);
        if (txn.getStatus() != TransactionStatus.PENDING) {
            return txn;
        }
        WalletEntity from = walletService.getWalletById(txn.getFromWalletId());
        WalletEntity to = walletService.getWalletById(txn.getToWalletId());

        Failure failure = checkTransfer(txn, from, to);
        if (failure != null) {
            return transactionService.markFailed(transactionId, failure.code, failure.reason);
        }

        // Update the wallets in ascending id order, so two opposite transfers can't deadlock on row locks.
        if (from.getId() < to.getId()) {
            walletService.debit(from.getId(), from.getVersion(), txn.getAmount());
            walletService.credit(to.getId(), to.getVersion(), txn.getAmount());
        } else {
            walletService.credit(to.getId(), to.getVersion(), txn.getAmount());
            walletService.debit(from.getId(), from.getVersion(), txn.getAmount());
        }
        return transactionService.markCompleted(transactionId);
    }

    /** Checks against the current wallet state; returns null when the transfer may go ahead. */
    private Failure checkTransfer(TransactionEntity txn, WalletEntity from, WalletEntity to) {
        if (from.getStatus() != WalletStatus.ACTIVE) {
            return new Failure(TransactionFailureCode.WALLET_NOT_ACTIVE, "Sender wallet " + from.getId() + " is " + from.getStatus());
        }
        if (to.getStatus() != WalletStatus.ACTIVE) {
            return new Failure(TransactionFailureCode.WALLET_NOT_ACTIVE, "Receiver wallet " + to.getId() + " is " + to.getStatus());
        }
        if (from.getCurrency() != txn.getCurrency() || to.getCurrency() != txn.getCurrency()) {
            return new Failure(TransactionFailureCode.CURRENCY_MISMATCH,
                    "Transfer currency " + txn.getCurrency() + " does not match both wallets");
        }
        BigDecimal max = limits.getMaxTransferAmount().setScale(2, RoundingMode.HALF_EVEN);
        if (txn.getAmount().compareTo(max) > 0) {
            return new Failure(TransactionFailureCode.AMOUNT_ABOVE_MAXIMUM,
                    "amount " + txn.getAmount() + " exceeds the maximum transfer amount " + max);
        }
        if (from.getBalance().compareTo(txn.getAmount()) < 0) {
            return new Failure(TransactionFailureCode.INSUFFICIENT_BALANCE,
                    "Sender wallet " + from.getId() + " has insufficient balance");
        }
        return null;
    }

    /** Returns or rejects a request whose idempotency key is already stored, without moving money again. */
    private TransactionEntity replay(TransactionEntity existing, WalletEntity fromWallet, WalletEntity toWallet,
                                     BigDecimal amount, TransferRequest request) {
        boolean samePayload = Objects.equals(existing.getFromWalletId(), fromWallet.getId())
                && Objects.equals(existing.getToWalletId(), toWallet.getId())
                && existing.getAmount().compareTo(amount) == 0
                && existing.getCurrency() == request.getCurrency();
        if (!samePayload) {
            throw new ApiException(ResponseCodeEnum.IDEMPOTENCY_KEY_REUSED,
                    "idempotencyKey was already used for a different transaction");
        }
        return switch (existing.getStatus()) {
            case COMPLETED -> existing;
            case FAILED -> throw failureToException(existing);
            case PENDING -> throw new ApiException(ResponseCodeEnum.TRANSACTION_IN_PROGRESS,
                    "Transaction " + existing.getId() + " is still being processed");
        };
    }

    private static ApiException failureToException(TransactionEntity failed) {
        ResponseCodeEnum code = switch (failed.getFailureCode()) {
            case INSUFFICIENT_BALANCE -> ResponseCodeEnum.INSUFFICIENT_BALANCE;
            case AMOUNT_ABOVE_MAXIMUM -> ResponseCodeEnum.TRANSACTION_LIMIT_EXCEEDED;
            case WALLET_NOT_ACTIVE -> ResponseCodeEnum.WALLET_NOT_ACTIVE;
            case CURRENCY_MISMATCH -> ResponseCodeEnum.CURRENCY_MISMATCH;
            case CONCURRENT_UPDATE -> ResponseCodeEnum.TRANSACTION_CONFLICT;
            case null, default -> ResponseCodeEnum.INTERNAL_ERROR;
        };
        return new ApiException(code, "Transaction " + failed.getId() + " failed: " + failed.getFailureReason());
    }

    private static void backOff() {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextInt(1, MAX_BACKOFF_MILLIS + 1));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while retrying a transfer", e);
        }
    }

    private void markFailedQuietly(Long transactionId, TransactionFailureCode code, String reason) {
        try {
            transactionService.markFailed(transactionId, code, reason);
        } catch (RuntimeException e) {
            log.error("Could not mark transaction {} as FAILED; it stays PENDING", transactionId, e);
        }
    }

    private static void requirePositiveId(Long id, String field) {
        if (id == null || id <= 0) {
            throw invalid(field + " must be a positive number");
        }
    }

    private static ApiException invalid(String message) {
        return new ApiException(ResponseCodeEnum.INVALID_REQUEST, message);
    }

    /** Reason a transfer was rejected by the balance checks. */
    private static final class Failure {

        private final TransactionFailureCode code;
        private final String reason;

        private Failure(TransactionFailureCode code, String reason) {
            this.code = code;
            this.reason = reason;
        }
    }
}
