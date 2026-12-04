package com.orders.common;

import lombok.Getter;

/**
 * Result codes returned in the {@code code} field of {@link ApiResponse}.
 * <p>
 * Numbering: {@code 0} = success; otherwise the first three digits match the HTTP status
 * (4xxx = client errors, 5xxx = server errors) and the last digit distinguishes specific cases.
 */
@Getter
public enum ResponseCodeEnum {

    SUCCESS(0),

    // 400 Bad Request
    BAD_REQUEST(4000),
    INVALID_REQUEST(4001),

    // 404 Not Found
    NOT_FOUND(4040),
    KEY_NOT_FOUND(4041),
    TABLE_EMPTY(4042),

    // Other client errors
    METHOD_NOT_ALLOWED(4050),
    NOT_ACCEPTABLE(4060),
    UNSUPPORTED_MEDIA_TYPE(4150),
    CLIENT_ERROR(4999),

    // Server errors
    INTERNAL_ERROR(5000),
    SERVICE_UNAVAILABLE(5030);

    private final int codeNumber;

    ResponseCodeEnum(int codeNumber) {
        this.codeNumber = codeNumber;
    }
}
