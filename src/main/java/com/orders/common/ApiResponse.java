package com.orders.common;

import lombok.Getter;
import lombok.Setter;

/**
 * Standard envelope for every HTTP response from this service.
 *
 * <pre>
 * { "success": true,  "data": {...}, "message": "Success",            "code": 0 }
 * { "success": false, "data": null,  "message": "Key not found: abc", "code": 4041 }
 * </pre>
 *
 * @param <T> type of the response payload
 */
@Getter
@Setter
public class ApiResponse<T> {

    public static final String SUCCESS_MESSAGE = "Success";

    /** Whether the request succeeded. */
    private boolean success;

    /** Response payload; null on failure. */
    private T data;

    /** Human-readable description. */
    private String message;

    /** Numeric result code, see {@link ResponseCodeEnum}. */
    private int code;

    public ApiResponse() {
    }

    public ApiResponse(boolean success, T data, String message, int code) {
        this.success = success;
        this.data = data;
        this.message = message;
        this.code = code;
    }

    public static <T> ApiResponse<T> buildSuccess(T data) {
        return buildSuccess(data, SUCCESS_MESSAGE);
    }

    public static <T> ApiResponse<T> buildSuccess(T data, String message) {
        return new ApiResponse<>(true, data, message, ResponseCodeEnum.SUCCESS.getCodeNumber());
    }

    public static <T> ApiResponse<T> buildFail(ResponseCodeEnum responseCode, String message) {
        return new ApiResponse<>(false, null, message, responseCode.getCodeNumber());
    }

    @Override
    public String toString() {
        return "ApiResponse{success=" + success + ", data=" + data + ", message='" + message + "', code=" + code + "}";
    }
}
