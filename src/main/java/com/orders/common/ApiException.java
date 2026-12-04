package com.orders.common;

import lombok.Getter;

/**
 * Thrown by services when a request fails validation or a business rule.
 * <p>
 * Carries the {@link ResponseCodeEnum} to return; {@code GlobalExceptionHandler} turns it into an
 * {@link ApiResponse} failure whose HTTP status is the first three digits of the code (e.g. 4001 -> 400).
 */
@Getter
public class ApiException extends RuntimeException {

    private final ResponseCodeEnum responseCode;

    public ApiException(ResponseCodeEnum responseCode, String message) {
        super(message);
        this.responseCode = responseCode;
    }

    /** HTTP status encoded in the response code: its first three digits. */
    public int httpStatus() {
        return responseCode.getCodeNumber() / 10;
    }
}
