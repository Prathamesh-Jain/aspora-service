package com.orders.controller;

import com.orders.common.ApiException;
import com.orders.common.ApiResponse;
import com.orders.common.ResponseCodeEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Wraps every error into an {@link ApiResponse} using {@link ApiResponse#buildFail}, so clients always
 * receive the same JSON shape.
 * <ul>
 *   <li>Spring MVC errors (405, 404 unknown path, malformed JSON, unsupported media type, ...) keep their status.</li>
 *   <li>{@link ApiException} (service validation / business rules) uses its own code and the status it encodes.</li>
 *   <li>Any other exception becomes 500 INTERNAL_ERROR.</li>
 * </ul>
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                             HttpStatusCode statusCode, WebRequest request) {
        HttpStatus status = HttpStatus.resolve(statusCode.value());
        String message = ex instanceof ErrorResponse errorResponse && errorResponse.getBody().getDetail() != null
                ? errorResponse.getBody().getDetail()
                : (status != null ? status.getReasonPhrase() : ex.getMessage());
        return ResponseEntity.status(statusCode).headers(headers)
                .body(ApiResponse.buildFail(toResponseCode(statusCode), message));
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiResponse<Void>> handleApiException(ApiException ex) {
        return ResponseEntity.status(ex.httpStatus())
                .body(ApiResponse.buildFail(ex.getResponseCode(), ex.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex) {
        log.error("Unhandled exception", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.buildFail(ResponseCodeEnum.INTERNAL_ERROR, "Something went wrong"));
    }

    private static ResponseCodeEnum toResponseCode(HttpStatusCode statusCode) {
        return switch (statusCode.value()) {
            case 400 -> ResponseCodeEnum.BAD_REQUEST;
            case 404 -> ResponseCodeEnum.NOT_FOUND;
            case 405 -> ResponseCodeEnum.METHOD_NOT_ALLOWED;
            case 406 -> ResponseCodeEnum.NOT_ACCEPTABLE;
            case 415 -> ResponseCodeEnum.UNSUPPORTED_MEDIA_TYPE;
            case 503 -> ResponseCodeEnum.SERVICE_UNAVAILABLE;
            default -> statusCode.is4xxClientError() ? ResponseCodeEnum.CLIENT_ERROR : ResponseCodeEnum.INTERNAL_ERROR;
        };
    }
}
