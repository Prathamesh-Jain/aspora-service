package com.orders.controller;

import com.orders.client.RedisClient;
import com.orders.common.ApiResponse;
import com.orders.common.ResponseCodeEnum;
import com.orders.controller.dto.RedisValueRequest;
import com.orders.controller.dto.RedisValueResponse;
import com.orders.entity.TempTableEntity;
import com.orders.service.PingService;
import com.orders.service.TestMysqlService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
public class HttpController {

    private final PingService pingService;
    private final RedisClient redisClient;
    private final TestMysqlService testMysqlService;

    public HttpController(PingService pingService, RedisClient redisClient, TestMysqlService testMysqlService) {
        this.pingService = pingService;
        this.redisClient = redisClient;
        this.testMysqlService = testMysqlService;
    }

    @GetMapping("/ping")
    public ResponseEntity<ApiResponse<String>> ping() {
        return ResponseEntity.ok(ApiResponse.buildSuccess(pingService.ping()));
    }

    @GetMapping( "/redis/{key}")
    public ResponseEntity<ApiResponse<RedisValueResponse>> getRedisValue(@PathVariable String key) {
        return redisClient.get(key)
                .map(value -> ResponseEntity.ok(ApiResponse.buildSuccess(new RedisValueResponse(key, value))))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.buildFail(ResponseCodeEnum.KEY_NOT_FOUND, "Key not found: " + key)));
    }

    @PostMapping("/redis/{key}")
    public ResponseEntity<ApiResponse<RedisValueResponse>> setRedisValue(@PathVariable String key,
                                                                         @RequestBody RedisValueRequest request) {
        if (request.getValue() == null) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.buildFail(ResponseCodeEnum.INVALID_REQUEST, "'value' is required"));
        }
        if (request.getTtlSeconds() == null) {
            redisClient.set(key, request.getValue());
        } else if (request.getTtlSeconds() > 0) {
            redisClient.set(key, request.getValue(), Duration.ofSeconds(request.getTtlSeconds()));
        } else {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.buildFail(ResponseCodeEnum.INVALID_REQUEST, "'ttlSeconds' must be greater than 0"));
        }
        return ResponseEntity.ok(ApiResponse.buildSuccess(new RedisValueResponse(key, request.getValue()), "Value stored"));
    }

    @PostMapping("/mysql/temp-table")
    public ResponseEntity<ApiResponse<TempTableEntity>> addTempTableRow() {
        return ResponseEntity.ok(ApiResponse.buildSuccess(testMysqlService.addRow(), "Row added"));
    }

    @GetMapping("/mysql/temp-table/latest")
    public ResponseEntity<ApiResponse<TempTableEntity>> getLatestTempTableRow() {
        return testMysqlService.getLatest()
                .map(row -> ResponseEntity.ok(ApiResponse.buildSuccess(row)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.buildFail(ResponseCodeEnum.TABLE_EMPTY, "temp-table has no rows")));
    }
}
