package com.trading.ws.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trading.events.KafkaTopics;
import com.trading.events.MarketDataEvent;
import com.trading.ws.store.MarketStateStore;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/**
 * Kafka listener for MarketDataEvent messages.
 * Broadcasts received market data quotes to all WebSocket clients.
 */
@Slf4j
@Component
public class MarketDataEventConsumer {

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @Autowired
    private MarketStateStore marketStateStore;

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * Consume market data events and broadcast to WebSocket clients.
     * Uses ConsumerRecord to extract the deserialized value, then converts
     * to MarketDataEvent via ObjectMapper.
     */
    @KafkaListener(topics = KafkaTopics.MARKET_DATA, groupId = "ws-gateway-group")
    public void consumeMarketData(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        try {
            MarketDataEvent marketData = objectMapper.convertValue(record.value(), MarketDataEvent.class);

            log.debug("Received market data event: {}", marketData.getSymbol());

            // Store latest quote in market state
            marketStateStore.updateMarketData(marketData);

            // Broadcast to all connected WebSocket clients on /topic/market
            messagingTemplate.convertAndSend("/topic/market", marketData);

            log.debug("BROADCAST MARKET DATA {} bid={} ask={} to UI clients",
                    marketData.getSymbol(), marketData.getBid(), marketData.getAsk());

            ack.acknowledge();
        } catch (Exception e) {
            log.error("Error processing market data event", e);
            ack.acknowledge(); // Ack to avoid infinite retry loop
        }
    }
}
