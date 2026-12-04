package com.orders.entity.enums;

/** Kind of money movement. TRANSFER moves funds between two wallets; DEPOSIT and WITHDRAWAL (cash) touch one wallet. */
public enum TransactionType {

    TRANSFER,
    DEPOSIT,
    WITHDRAWAL
}
