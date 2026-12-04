package com.orders.client;

import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.DeleteItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.ListTablesRequest;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Thin wrapper around the AWS SDK v2 {@link DynamoDbClient}.
 * Use {@link #rawClient()} for operations not covered here.
 */
@Component
public class DynamoClient {

    private final DynamoDbClient dynamoDbClient;

    public DynamoClient(DynamoDbClient dynamoDbClient) {
        this.dynamoDbClient = dynamoDbClient;
    }

    public Optional<Map<String, AttributeValue>> getItem(String tableName, Map<String, AttributeValue> key) {
        GetItemResponse response = dynamoDbClient.getItem(GetItemRequest.builder()
                .tableName(tableName)
                .key(key)
                .consistentRead(true)
                .build());
        return response.hasItem() ? Optional.of(response.item()) : Optional.empty();
    }

    public void putItem(String tableName, Map<String, AttributeValue> item) {
        dynamoDbClient.putItem(PutItemRequest.builder()
                .tableName(tableName)
                .item(item)
                .build());
    }

    public void deleteItem(String tableName, Map<String, AttributeValue> key) {
        dynamoDbClient.deleteItem(DeleteItemRequest.builder()
                .tableName(tableName)
                .key(key)
                .build());
    }

    public List<Map<String, AttributeValue>> query(QueryRequest request) {
        return dynamoDbClient.query(request).items();
    }

    public DynamoDbClient rawClient() {
        return dynamoDbClient;
    }

    /** Returns true if DynamoDB answers a ListTables call. */
    public boolean isHealthy() {
        try {
            dynamoDbClient.listTables(ListTablesRequest.builder().limit(1).build());
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
