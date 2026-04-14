package com.trading.execution.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * Kafka serialization/deserialization configuration.
 * Registers Jackson modules needed for proper Java 8 time type handling.
 */
@Configuration
public class KafkaConfig {
}
