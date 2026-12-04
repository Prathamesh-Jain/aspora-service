package com.orders.client;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisClientTest {

    private StringRedisTemplate template;
    private ValueOperations<String, String> ops;
    private RedisClient client;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        template = mock(StringRedisTemplate.class);
        ops = mock(ValueOperations.class);
        when(template.opsForValue()).thenReturn(ops);
        client = new RedisClient(template);
    }

    @Test
    void getReturnsValueWhenPresent() {
        when(ops.get("k")).thenReturn("v");
        assertThat(client.get("k")).contains("v");
    }

    @Test
    void getReturnsEmptyWhenMissing() {
        assertThat(client.get("missing")).isEmpty();
    }

    @Test
    void setWithTtlDelegatesToTemplate() {
        client.set("k", "v", Duration.ofMinutes(5));
        verify(ops).set("k", "v", Duration.ofMinutes(5));
    }

    @Test
    void setIfAbsentTreatsNullAsFalse() {
        when(ops.setIfAbsent("k", "v", Duration.ofSeconds(1))).thenReturn(null);
        assertThat(client.setIfAbsent("k", "v", Duration.ofSeconds(1))).isFalse();
    }
}
