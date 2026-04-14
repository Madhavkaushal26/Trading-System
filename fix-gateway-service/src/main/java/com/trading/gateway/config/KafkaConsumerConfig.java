package com.trading.gateway.config;

import com.trading.events.ExecutionReportEvent;
import com.trading.events.OrderRejectEvent;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.support.serializer.JsonDeserializer;

import java.util.HashMap;
import java.util.Map;

/**
 * Kafka consumer configuration for FIX gateway service.
 * Configures JSON deserialization with trusted packages.
 * JSR310 support is provided by the primary ObjectMapper bean in KafkaConfig.
 */
@Slf4j
@EnableKafka
@Configuration
public class KafkaConsumerConfig {

    @Bean
    public ConsumerFactory<String, ExecutionReportEvent> executionReportConsumerFactory() {
        Map<String, Object> configProps = new HashMap<>();
        configProps.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:9092");
        configProps.put(ConsumerConfig.GROUP_ID_CONFIG, "fix-gateway-group");
        configProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        configProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, JsonDeserializer.class);
        configProps.put(JsonDeserializer.VALUE_DEFAULT_TYPE, ExecutionReportEvent.class.getName());
        configProps.put(JsonDeserializer.TRUSTED_PACKAGES, "com.trading.events");
        configProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");

        JsonDeserializer<ExecutionReportEvent> deserializer = new JsonDeserializer<>(ExecutionReportEvent.class, false);
        return new DefaultKafkaConsumerFactory<>(configProps,
                new StringDeserializer(),
                deserializer);
    }

    @Bean
    public ConsumerFactory<String, OrderRejectEvent> orderRejectConsumerFactory() {
        Map<String, Object> configProps = new HashMap<>();
        configProps.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:9092");
        configProps.put(ConsumerConfig.GROUP_ID_CONFIG, "fix-gateway-group");
        configProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        configProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, JsonDeserializer.class);
        configProps.put(JsonDeserializer.VALUE_DEFAULT_TYPE, OrderRejectEvent.class.getName());
        configProps.put(JsonDeserializer.TRUSTED_PACKAGES, "com.trading.events");
        configProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");

        JsonDeserializer<OrderRejectEvent> deserializer = new JsonDeserializer<>(OrderRejectEvent.class, false);
        return new DefaultKafkaConsumerFactory<>(configProps,
                new StringDeserializer(),
                deserializer);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, ExecutionReportEvent> executionReportListenerContainerFactory() {
        ConcurrentKafkaListenerContainerFactory<String, ExecutionReportEvent> factory = new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(executionReportConsumerFactory());
        return factory;
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, OrderRejectEvent> orderRejectListenerContainerFactory() {
        ConcurrentKafkaListenerContainerFactory<String, OrderRejectEvent> factory = new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(orderRejectConsumerFactory());
        return factory;
    }
}
