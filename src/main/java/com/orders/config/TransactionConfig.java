package com.orders.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * Registers the transaction settings.
 */
@Configuration
@EnableConfigurationProperties(TransactionLimitProperties.class)
public class TransactionConfig {
}
