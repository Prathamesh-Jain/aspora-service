package com.orders.client;

import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.ListTablesRequest;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DynamoClientTest {

    private final DynamoDbClient dynamoDbClient = mock(DynamoDbClient.class);
    private final DynamoClient client = new DynamoClient(dynamoDbClient);

    private static final Map<String, AttributeValue> KEY = Map.of("id", AttributeValue.fromS("p-1"));

    @Test
    void getItemReturnsItemWhenPresent() {
        Map<String, AttributeValue> item = Map.of("id", AttributeValue.fromS("p-1"), "amount", AttributeValue.fromN("100"));
        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().item(item).build());

        assertThat(client.getItem("items", KEY)).contains(item);
    }

    @Test
    void getItemReturnsEmptyWhenMissing() {
        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().build());

        assertThat(client.getItem("items", KEY)).isEmpty();
    }

    @Test
    void putItemSendsTableAndItem() {
        client.putItem("items", KEY);
        verify(dynamoDbClient).putItem(PutItemRequest.builder().tableName("items").item(KEY).build());
    }

    @Test
    void isHealthyIsFalseWhenDynamoFails() {
        when(dynamoDbClient.listTables(any(ListTablesRequest.class))).thenThrow(new RuntimeException("unreachable"));
        assertThat(client.isHealthy()).isFalse();
    }
}
