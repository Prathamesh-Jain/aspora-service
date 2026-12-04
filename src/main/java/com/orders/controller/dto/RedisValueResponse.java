package com.orders.controller.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * Response data for the {@code /redis/{key}} endpoints.
 */
@Getter
@Setter
public class RedisValueResponse {

    private String key;
    private String value;

    public RedisValueResponse() {
    }

    public RedisValueResponse(String key, String value) {
        this.key = key;
        this.value = value;
    }

}
