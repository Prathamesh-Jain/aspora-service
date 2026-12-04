package com.orders.service;

import com.orders.common.ApiException;
import com.orders.common.ResponseCodeEnum;
import com.orders.controller.dto.CreateWalletRequest;
import com.orders.entity.UserEntity;
import com.orders.entity.WalletEntity;
import com.orders.entity.enums.Currency;
import com.orders.entity.enums.UserStatus;
import com.orders.repository.WalletRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * Business logic for the {@code wallets} table; the only class that uses {@link WalletRepository}.
 * User data is read through {@link UserService}.
 */
@Service
public class WalletService {

    private static final Logger log = LoggerFactory.getLogger(WalletService.class);

    /** Single supported currency for now. */
    static final Currency DEFAULT_CURRENCY = Currency.INR;

    private final WalletRepository walletRepository;
    private final UserService userService;

    public WalletService(WalletRepository walletRepository, UserService userService) {
        this.walletRepository = walletRepository;
        this.userService = userService;
    }

    /**
     * Returns the user's wallet (with {@code created = true} if this call made it), creating it with {@code initialBalance} if the user has none yet.
     * <p>
     * Idempotent: if a wallet already exists it is returned unchanged and {@code initialBalance} is ignored.
     * <p>
     * Concurrency is handled optimistically by the unique key {@code uk_wallets_user_id} instead of a lock:
     * concurrent callers may all try the insert, exactly one succeeds, and the others catch the constraint
     * violation and return the winner's wallet.
     * <p>
     * Runs with {@link Propagation#NEVER}: a failed insert marks its transaction rollback-only and leaves the
     * session unusable, so the insert and the re-read must each run in their own transaction (each repository
     * call opens one). Calling this from inside an existing transaction is rejected.
     *
     * @throws ApiException INVALID_REQUEST, USER_NOT_FOUND or USER_NOT_ACTIVE
     */
    @Transactional(propagation = Propagation.NEVER)
    public WalletCreationResult createWalletForUser(Long userId, CreateWalletRequest request) {
        validateCreateWalletRequest(userId, request);

        return walletRepository.findByUserId(userId)
                .map(existing -> new WalletCreationResult(existing, false))
                .orElseGet(() -> insertWallet(userId, request));
    }

    private WalletCreationResult insertWallet(Long userId, CreateWalletRequest request) {
        WalletEntity wallet = new WalletEntity(userId, DEFAULT_CURRENCY);
        wallet.setBalance(request.getInitialBalance().setScale(2, RoundingMode.HALF_EVEN));
        try {
            return new WalletCreationResult(walletRepository.saveAndFlush(wallet), true);
        } catch (DataIntegrityViolationException e) {
            // Most likely a concurrent request created the wallet first (uk_wallets_user_id). If no wallet
            // exists, the violation was something else (e.g. the user was deleted), so rethrow it.
            log.info("Wallet insert for user {} hit a constraint; returning the existing wallet", userId);
            WalletEntity existing = walletRepository.findByUserId(userId).orElseThrow(() -> e);
            return new WalletCreationResult(existing, false);
        }
    }

    /** Validates a create-wallet request without side effects: fields first, then the user's existence and status. */
    void validateCreateWalletRequest(Long userId, CreateWalletRequest request) {
        if (userId == null || userId <= 0) {
            throw invalid("userId must be a positive number");
        }
        if (request == null) {
            throw invalid("Request body is required");
        }
        BigDecimal initialBalance = request.getInitialBalance();
        if (initialBalance == null) {
            throw invalid("initialBalance is required");
        }
        if (initialBalance.setScale(2, RoundingMode.HALF_EVEN).compareTo(BigDecimal.ZERO) < 0) {
            throw invalid("initialBalance must be zero or more");
        }

        UserEntity user = userService.getUserById(userId);
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ApiException(ResponseCodeEnum.USER_NOT_ACTIVE, "User " + userId + " is not active");
        }
    }

    /**
     * @throws ApiException WALLET_NOT_FOUND if the user has no wallet
     */
    @Transactional(readOnly = true)
    public WalletEntity getWalletByUserId(Long userId) {
        return walletRepository.findByUserId(userId).orElseThrow(() -> new ApiException(
                ResponseCodeEnum.WALLET_NOT_FOUND, "Wallet not found for user " + userId));
    }

    /**
     * @throws ApiException WALLET_NOT_FOUND
     */
    @Transactional(readOnly = true)
    public WalletEntity getWalletById(Long walletId) {
        return walletRepository.findById(walletId).orElseThrow(() -> new ApiException(
                ResponseCodeEnum.WALLET_NOT_FOUND, "Wallet not found: " + walletId));
    }

    /**
     * Debits the wallet with an optimistic check: succeeds only if the wallet is still at {@code expectedVersion}
     * and its balance covers {@code amount}; the version is incremented. Must run inside the caller's transaction.
     *
     * @throws OptimisticLockingFailureException if the wallet changed since it was read
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void debit(Long walletId, Long expectedVersion, BigDecimal amount) {
        int updated = walletRepository.debitIfVersionMatches(walletId, expectedVersion,
                amount.setScale(2, RoundingMode.HALF_EVEN), LocalDateTime.now(ZoneOffset.UTC));
        if (updated != 1) {
            throw new OptimisticLockingFailureException(
                    "Wallet " + walletId + " changed since version " + expectedVersion + " or cannot cover the debit");
        }
    }

    /**
     * Credits the wallet with an optimistic check: succeeds only if the wallet is still at
     * {@code expectedVersion}; the version is incremented. Must run inside the caller's transaction.
     *
     * @throws OptimisticLockingFailureException if the wallet changed since it was read
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void credit(Long walletId, Long expectedVersion, BigDecimal amount) {
        int updated = walletRepository.creditIfVersionMatches(walletId, expectedVersion,
                amount.setScale(2, RoundingMode.HALF_EVEN), LocalDateTime.now(ZoneOffset.UTC));
        if (updated != 1) {
            throw new OptimisticLockingFailureException(
                    "Wallet " + walletId + " changed since version " + expectedVersion);
        }
    }

    private static ApiException invalid(String message) {
        return new ApiException(ResponseCodeEnum.INVALID_REQUEST, message);
    }
}
