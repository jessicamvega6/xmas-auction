package com.xmasauction.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

@Configuration
@Profile("dynamo")
public class DynamoConfig {
    @Bean
    DynamoDbClient dynamoDbClient() {
        // Region and credentials come from the Lambda environment.
        return DynamoDbClient.builder().httpClient(UrlConnectionHttpClient.create()).build();
    }
}
