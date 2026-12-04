package com.orders.entity.enums;

/** Lifecycle status of a wallet. Only ACTIVE wallets can be debited or credited. */
public enum WalletStatus {

    ACTIVE,
    FROZEN,
    CLOSED
}
