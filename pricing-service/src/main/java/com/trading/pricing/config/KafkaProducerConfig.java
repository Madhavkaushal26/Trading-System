package com.trading.pricing.config;

import com.trading.events.OptionPriceEvent;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JsonSerializer;

/**
 * Kafka producer configuration for the Pricing Service.
 * Sets up templates for OptionPriceEvent serialization.
 */
@Configuration
public class KafkaProducerConfig {

    /**
     * Producer factory for OptionPriceEvent serialization.
     */
    @Bean(name = "optionPriceProducerFactory")
    public ProducerFactory<String, OptionPriceEvent> optionPriceProducerFactory(KafkaProperties kafkaProperties) {
        return new DefaultKafkaProducerFactory<>(
                kafkaProperties.buildProducerProperties(null),
                new org.apache.kafka.common.serialization.StringSerializer(),
                new JsonSerializer<>());
    }

    /**
     * Kafka template for sending OptionPriceEvents.
     */
    @Bean
    public KafkaTemplate<String, OptionPriceEvent> optionPriceKafkaTemplate(
            ProducerFactory<String, OptionPriceEvent> optionPriceProducerFactory) {
        return new KafkaTemplate<>(optionPriceProducerFactory);
    }
}
