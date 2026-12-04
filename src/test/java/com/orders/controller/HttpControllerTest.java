package com.orders.controller;

import com.orders.client.RedisClient;
import com.orders.common.ResponseCodeEnum;
import com.orders.entity.TempTableEntity;
import com.orders.service.PingService;
import com.orders.service.TestMysqlService;
import com.orders.service.TransactionManagementService;
import com.orders.service.UserService;
import com.orders.service.WalletService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HttpController.class)
@Import(PingService.class)
class HttpControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RedisClient redisClient;

    @MockitoBean
    private TestMysqlService testMysqlService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private WalletService walletService;

    @MockitoBean
    private TransactionManagementService transactionManagementService;

    @Test
    void addTempTableRowReturnsNewId() throws Exception {
        when(testMysqlService.addRow()).thenReturn(new TempTableEntity(5L));

        expectSuccess(mockMvc.perform(post("/mysql/temp-table")))
                .andExpect(jsonPath("$.message").value("Row added"))
                .andExpect(jsonPath("$.data.id").value(5));
    }

    @Test
    void getLatestTempTableRowReturnsHighestId() throws Exception {
        when(testMysqlService.getLatest()).thenReturn(Optional.of(new TempTableEntity(9L)));

        expectSuccess(mockMvc.perform(get("/mysql/temp-table/latest")))
                .andExpect(jsonPath("$.data.id").value(9));
    }

    @Test
    void getLatestTempTableRowReturns404WhenEmpty() throws Exception {
        when(testMysqlService.getLatest()).thenReturn(Optional.empty());

        expectFail(mockMvc.perform(get("/mysql/temp-table/latest")), ResponseCodeEnum.TABLE_EMPTY)
                .andExpect(status().isNotFound());
    }

    @Test
    void pingReturnsPong() throws Exception {
        expectSuccess(mockMvc.perform(get("/ping")))
                .andExpect(jsonPath("$.data").value("pong"));
    }

    @Test
    void pingRejectsPost() throws Exception {
        expectFail(mockMvc.perform(post("/ping")), ResponseCodeEnum.METHOD_NOT_ALLOWED)
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void unknownPathReturns404InApiResponse() throws Exception {
        expectFail(mockMvc.perform(get("/nope")), ResponseCodeEnum.NOT_FOUND)
                .andExpect(status().isNotFound());
    }

    @Test
    void getRedisValueReturnsValue() throws Exception {
        when(redisClient.get("user:1")).thenReturn(Optional.of("alice"));

        expectSuccess(mockMvc.perform(get("/redis/user:1")))
                .andExpect(jsonPath("$.data.key").value("user:1"))
                .andExpect(jsonPath("$.data.value").value("alice"));
    }

    @Test
    void getRedisValueReturns404WhenMissing() throws Exception {
        when(redisClient.get("missing")).thenReturn(Optional.empty());

        expectFail(mockMvc.perform(get("/redis/missing")), ResponseCodeEnum.KEY_NOT_FOUND)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Key not found: missing"));
    }

    @Test
    void setRedisValueWithoutTtl() throws Exception {
        expectSuccess(mockMvc.perform(post("/redis/user:1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":\"alice\"}")))
                .andExpect(jsonPath("$.message").value("Value stored"))
                .andExpect(jsonPath("$.data.key").value("user:1"))
                .andExpect(jsonPath("$.data.value").value("alice"));

        verify(redisClient).set("user:1", "alice");
    }

    @Test
    void setRedisValueWithTtl() throws Exception {
        expectSuccess(mockMvc.perform(post("/redis/session:abc")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"value\":\"token\",\"ttlSeconds\":60}")));

        verify(redisClient).set("session:abc", "token", Duration.ofSeconds(60));
    }

    @Test
    void setRedisValueRejectsMissingValue() throws Exception {
        expectFail(mockMvc.perform(post("/redis/user:1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")), ResponseCodeEnum.INVALID_REQUEST)
                .andExpect(status().isBadRequest());

        verifyNoInteractions(redisClient);
    }

    @Test
    void setRedisValueRejectsNonPositiveTtl() throws Exception {
        expectFail(mockMvc.perform(post("/redis/user:1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":\"alice\",\"ttlSeconds\":0}")), ResponseCodeEnum.INVALID_REQUEST)
                .andExpect(status().isBadRequest());

        verifyNoInteractions(redisClient);
    }

    @Test
    void setRedisValueRejectsMalformedJson() throws Exception {
        expectFail(mockMvc.perform(post("/redis/user:1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not json")), ResponseCodeEnum.BAD_REQUEST)
                .andExpect(status().isBadRequest());
    }

    @Test
    void returns500InApiResponseWhenRedisIsDown() throws Exception {
        when(redisClient.get(anyString())).thenThrow(new RedisConnectionFailureException("down"));

        expectFail(mockMvc.perform(get("/redis/user:1")), ResponseCodeEnum.INTERNAL_ERROR)
                .andExpect(status().isInternalServerError());
    }

    private static ResultActions expectSuccess(ResultActions result) throws Exception {
        return result
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value(ResponseCodeEnum.SUCCESS.getCodeNumber()));
    }

    private static ResultActions expectFail(ResultActions result, ResponseCodeEnum code) throws Exception {
        return result
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(code.getCodeNumber()))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }
}
