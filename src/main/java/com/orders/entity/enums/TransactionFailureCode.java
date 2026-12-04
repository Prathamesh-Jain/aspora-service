package com.orders.entity.enums;

/** Machine-readable reason a transaction moved to FAILED. */
public enum TransactionFailureCode {

    INSUFFICIENT_BALANCE,
    AMOUNT_BELOW_MINIMUM,
    AMOUNT_ABOVE_MAXIMUM,
    WALLET_NOT_FOUND,
    WALLET_NOT_ACTIVE,
    USER_NOT_ACTIVE,
    CURRENCY_MISMATCH,
    CONCURRENT_UPDATE,
    SYSTEM_ERROR
}
