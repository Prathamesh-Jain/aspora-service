package com.orders.controller;

import com.orders.client.RedisClient;
import com.orders.common.ApiResponse;
import com.orders.common.ResponseCodeEnum;
import com.orders.controller.dto.CreateWalletRequest;
import com.orders.controller.dto.RedisValueRequest;
import com.orders.controller.dto.RedisValueResponse;
import com.orders.controller.dto.RegisterUserRequest;
import com.orders.controller.dto.TransactionResponse;
import com.orders.controller.dto.TransferRequest;
import com.orders.controller.dto.UserResponse;
import com.orders.controller.dto.WalletResponse;
import com.orders.entity.TempTableEntity;
import com.orders.service.PingService;
import com.orders.service.TestMysqlService;
import com.orders.service.TransactionManagementService;
import com.orders.service.UserService;
import com.orders.service.WalletCreationResult;
import com.orders.service.WalletService;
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
    private final UserService userService;
    private final WalletService walletService;
    private final TransactionManagementService transactionManagementService;

    public HttpController(PingService pingService, RedisClient redisClient, TestMysqlService testMysqlService,
                          UserService userService, WalletService walletService,
                          TransactionManagementService transactionManagementService) {
        this.pingService = pingService;
        this.redisClient = redisClient;
        this.testMysqlService = testMysqlService;
        this.userService = userService;
        this.walletService = walletService;
        this.transactionManagementService = transactionManagementService;
    }

    @GetMapping("/ping")
    public ResponseEntity<ApiResponse<String>> ping() {
        return ResponseEntity.ok(ApiResponse.buildSuccess(pingService.ping()));
    }

    /** Registers a new user. Validation failures (400/409) are raised by the service. */
    @PostMapping("/users")
    public ResponseEntity<ApiResponse<UserResponse>> registerUser(@RequestBody RegisterUserRequest request) {
        UserResponse user = UserResponse.from(userService.registerNewUser(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.buildSuccess(user, "User registered"));
    }

    /**
     * Creates the user's wallet with the given starting balance: 201 if created, 200 with the existing wallet
     * (balance unchanged) if the user already has one.
     */
    @PostMapping("/users/{userId}/wallets")
    public ResponseEntity<ApiResponse<WalletResponse>> createWallet(@PathVariable Long userId,
                                                                    @RequestBody CreateWalletRequest request) {
        WalletCreationResult result = walletService.createWalletForUser(userId, request);
        WalletResponse wallet = WalletResponse.from(result.getWallet());
        return result.isCreated()
                ? ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.buildSuccess(wallet, "Wallet created"))
                : ResponseEntity.ok(ApiResponse.buildSuccess(wallet, "Wallet already exists"));
    }

    /**
     * Transfers money between two users' wallets. Returns 201 with the COMPLETED transaction; a retry with the same
     * idempotencyKey returns the same transaction without moving money again. Validation and business failures
     * (400/404/409/422) are raised by the service.
     */
    @PostMapping("/transfers")
    public ResponseEntity<ApiResponse<TransactionResponse>> transfer(@RequestBody TransferRequest request) {
        TransactionResponse txn = TransactionResponse.from(transactionManagementService.transferAmount(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.buildSuccess(txn, "Transfer completed"));
    }
}
