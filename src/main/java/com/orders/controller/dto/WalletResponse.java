package com.orders.controller.dto;

import com.orders.entity.WalletEntity;
import com.orders.entity.enums.Currency;
import com.orders.entity.enums.WalletStatus;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * A wallet as returned by the HTTP API. Timestamps are UTC.
 */
@Getter
@Setter
public class WalletResponse {

    private Long id;
    private Long userId;
    private BigDecimal balance;
    private Currency currency;
    private WalletStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public WalletResponse() {
    }

    public static WalletResponse from(WalletEntity wallet) {
        WalletResponse response = new WalletResponse();
        response.setId(wallet.getId());
        response.setUserId(wallet.getUserId());
        response.setBalance(wallet.getBalance().setScale(2, RoundingMode.HALF_EVEN));
        response.setCurrency(wallet.getCurrency());
        response.setStatus(wallet.getStatus());
        response.setCreatedAt(wallet.getCreatedAt());
        response.setUpdatedAt(wallet.getUpdatedAt());
        return response;
    }
}
