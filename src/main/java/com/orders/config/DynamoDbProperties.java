package com.orders.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings bound from {@code aws.dynamodb.*} in application.properties.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "aws.dynamodb")
public class DynamoDbProperties {

    /** AWS region, e.g. us-east-1. */
    private String region;

    /** Optional endpoint override, e.g. http://localhost:8000 for DynamoDB Local. Empty = real AWS. */
    private String endpoint;

    /** Optional static access key. Empty = default AWS credentials chain. */
    private String accessKey;

    /** Optional static secret key. Empty = default AWS credentials chain. */
    private String secretKey;

}
