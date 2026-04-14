package com.trading.utils;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Utility for consuming and verifying Kafka messages.
 */
public class KafkaTestConsumer {

    private final String bootstrapServers;
    private final String topic;
    private Consumer<String, String> consumer;

    public KafkaTestConsumer(String bootstrapServers, String topic) {
        this.bootstrapServers = bootstrapServers;
        this.topic = topic;
    }

    /**
     * Start consuming from the latest offset with a unique group ID for this test.
     */
    public void start() {
        var props = new java.util.Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "integration-test-" + UUID.randomUUID());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());

        consumer = new KafkaConsumer<>(props);
        consumer.subscribe(Collections.singletonList(topic));
    }

    /**
     * Poll messages from the topic.
     */
    public List<String> poll(int maxRecords) {
        var records = consumer.poll(Duration.ofSeconds(1));
        List<String> messages = new ArrayList<>();
        for (ConsumerRecord<String, String> record : records) {
            messages.add(record.value());
        }
        return messages;
    }

    /**
     * Close the consumer.
     */
    public void close() {
        if (consumer != null) {
            consumer.close();
        }
    }
}
