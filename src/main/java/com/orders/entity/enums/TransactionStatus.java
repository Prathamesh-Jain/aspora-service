package com.orders.entity.enums;

/** Transaction lifecycle: PENDING then COMPLETED or FAILED (both final). */
public enum TransactionStatus {

    PENDING,
    COMPLETED,
    FAILED
}
