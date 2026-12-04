package com.orders.common;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class ApiResponseTest {

    @Test
    void buildSuccessUsesDefaults() {
        ApiResponse<String> response = ApiResponse.buildSuccess("pong");

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getData()).isEqualTo("pong");
        assertThat(response.getMessage()).isEqualTo("Success");
        assertThat(response.getCode()).isEqualTo(ResponseCodeEnum.SUCCESS.getCodeNumber()).isZero();
    }

    @Test
    void buildSuccessWithCustomMessage() {
        ApiResponse<Integer> response = ApiResponse.buildSuccess(42, "Created");

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getData()).isEqualTo(42);
        assertThat(response.getMessage()).isEqualTo("Created");
        assertThat(response.getCode()).isZero();
    }

    @Test
    void buildFailUsesEnumCodeNumber() {
        ApiResponse<Object> response = ApiResponse.buildFail(ResponseCodeEnum.KEY_NOT_FOUND, "Key not found: x");

        assertThat(response.isSuccess()).isFalse();
        assertThat(response.getData()).isNull();
        assertThat(response.getMessage()).isEqualTo("Key not found: x");
        assertThat(response.getCode()).isEqualTo(4041);
    }

    @Test
    void codeNumbersAreUnique() {
        long distinct = Arrays.stream(ResponseCodeEnum.values()).mapToInt(ResponseCodeEnum::getCodeNumber).distinct().count();
        assertThat(distinct).isEqualTo(ResponseCodeEnum.values().length);
    }
}
