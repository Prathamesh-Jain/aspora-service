package com.orders.controller.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Body for creating a user's wallet. The user id comes from the URL ({@code /users/{userId}/wallets}).
 */
@Getter
@Setter
public class CreateWalletRequest {

    /** Starting balance (required, zero or more); rounded to 2 decimal places, HALF_EVEN. */
    private BigDecimal initialBalance;

    public CreateWalletRequest() {
    }

    public CreateWalletRequest(BigDecimal initialBalance) {
        this.initialBalance = initialBalance;
    }
}
