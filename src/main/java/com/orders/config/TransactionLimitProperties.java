package com.orders.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * Settings bound from {@code transactions.limits.*} in application.properties.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "transactions.limits")
public class TransactionLimitProperties {

    /** Largest amount a single transfer may move. */
    private BigDecimal maxTransferAmount = new BigDecimal("100000.00");
}
