package com.orders.controller.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * Body for {@code POST /redis/{key}}.
 */
@Getter
@Setter
public class RedisValueRequest {

    /** Value to store (required). */
    private String value;

    /** Optional expiry in seconds; omit or null to keep the key forever. */
    private Long ttlSeconds;

    public RedisValueRequest() {
    }

    public RedisValueRequest(String value, Long ttlSeconds) {
        this.value = value;
        this.ttlSeconds = ttlSeconds;
    }

}
