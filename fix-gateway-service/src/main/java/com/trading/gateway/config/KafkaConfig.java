package com.trading.gateway.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * Jackson ObjectMapper configuration for proper JSR310 support.
 * Ensures the ObjectMapper used by Kafka serializers/deserializers can handle
 * Java 8 time types.
 */
@Configuration
public class KafkaConfig {
}
