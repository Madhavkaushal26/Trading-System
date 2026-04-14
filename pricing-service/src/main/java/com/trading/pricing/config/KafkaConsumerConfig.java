package com.trading.pricing.config;

import com.trading.events.TradeEvent;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.support.serializer.JsonDeserializer;

/**
 * Kafka consumer configuration for the Pricing Service.
 * Sets up listeners for TradeEvent deserialization.
 * JSR310 support is provided by the primary ObjectMapper bean in KafkaConfig.
 */
@Configuration
@EnableKafka
public class KafkaConsumerConfig {

    /**
     * Consumer factory for TradeEvent deserialization.
     */
    @Bean
    public ConsumerFactory<String, TradeEvent> consumerFactory(KafkaProperties kafkaProperties) {
        JsonDeserializer<TradeEvent> deserializer = new JsonDeserializer<>(TradeEvent.class, false);
        return new DefaultKafkaConsumerFactory<>(
                kafkaProperties.buildConsumerProperties(null),
                new org.apache.kafka.common.serialization.StringDeserializer(),
                deserializer);
    }

    /**
     * Kafka listener container factory.
     */
    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, TradeEvent> kafkaListenerContainerFactory(
            ConsumerFactory<String, TradeEvent> consumerFactory) {
        ConcurrentKafkaListenerContainerFactory<String, TradeEvent> factory = new ConcurrentKafkaListenerContainerFactory<>();
        factory.setCommonErrorHandler(new org.springframework.kafka.listener.DefaultErrorHandler());
        factory.setConcurrency(3);
        factory.getContainerProperties().setPollTimeout(3000);
        factory.setConsumerFactory(consumerFactory);
        return factory;
    }
}
