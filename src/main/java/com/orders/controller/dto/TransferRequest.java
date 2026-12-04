package com.orders.controller.dto;

import com.orders.entity.enums.Currency;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Request to move money from one user's wallet to another's.
 */
@Getter
@Setter
public class TransferRequest {

    /** User whose wallet is debited (required). */
    private Long fromUserId;

    /** User whose wallet is credited (required, different from {@code fromUserId}). */
    private Long toUserId;

    /** Amount to move (required, greater than zero after rounding to 2 decimals HALF_EVEN). */
    private BigDecimal amount;

    /** Currency of the amount (required); must match both wallets. */
    private Currency currency;

    /** Client-generated key (required, at most 64 characters); a retry with the same key never moves money twice. */
    private String idempotencyKey;

    /** Optional note, at most 255 characters. */
    private String description;

    public TransferRequest() {
    }

    public TransferRequest(Long fromUserId, Long toUserId, BigDecimal amount, Currency currency,
                           String idempotencyKey, String description) {
        this.fromUserId = fromUserId;
        this.toUserId = toUserId;
        this.amount = amount;
        this.currency = currency;
        this.idempotencyKey = idempotencyKey;
        this.description = description;
    }
}
