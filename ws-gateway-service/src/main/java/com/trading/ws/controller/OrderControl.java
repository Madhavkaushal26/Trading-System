package com.trading.ws.controller;

import com.trading.events.CancelRequestEvent;
import com.trading.events.KafkaTopics;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

import java.time.Instant;
import java.util.UUID;

/**
 * WebSocket message handler for order operations.
 * Receives messages from UI clients and routes them to Kafka topics.
 */
@Slf4j
@Controller
public class OrderControl {

    private final KafkaTemplate<String, CancelRequestEvent> kafkaTemplate;

    public OrderControl(KafkaTemplate<String, CancelRequestEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Handle cancel order request from UI.
     * Client sends: POST /app/cancel with body { clOrdId, origClOrdId, symbol, side
     * }
     * 
     * This method publishes a CancelRequestEvent to the orders.cancel Kafka topic,
     * which is consumed by the order-service for processing.
     *
     * @param cancelPayload the cancel request payload
     */
    @MessageMapping("/cancel")
    public void handleCancelOrder(@Payload CancelPayload cancelPayload) {
        try {
            log.debug("Received cancel request from UI: clOrdId={} origClOrdId={}",
                    cancelPayload.getClOrdId(), cancelPayload.getOrigClOrdId());

            // Create CancelRequestEvent using constructor
            CancelRequestEvent cancelEvent = new CancelRequestEvent();
            cancelEvent.setEventId(java.util.UUID.randomUUID().toString());
            cancelEvent.setEventTime(java.time.Instant.now().toString());
            cancelEvent.setEventType("ORDER_CANCEL");
            cancelEvent.setClOrdId(cancelPayload.getClOrdId());
            cancelEvent.setOrigClOrdId(cancelPayload.getOrigClOrdId());
            cancelEvent.setSymbol(cancelPayload.getSymbol());
            cancelEvent.setSide(cancelPayload.getSide() != null ? cancelPayload.getSide().charAt(0) : '1');

            // Publish to Kafka for order-service to process
            kafkaTemplate.send(KafkaTopics.ORDERS_CANCEL, cancelPayload.getClOrdId(), cancelEvent);

            log.info("Published cancel request to Kafka: clOrdId={}", cancelPayload.getClOrdId());

        } catch (Exception e) {
            log.error("Error handling cancel request", e);
        }
    }

    /**
     * Payload class for cancel order requests from UI.
     */
    public static class CancelPayload {
        private String clOrdId;
        private String origClOrdId;
        private String symbol;
        private String side;

        public CancelPayload() {
        }

        public CancelPayload(String clOrdId, String origClOrdId, String symbol, String side) {
            this.clOrdId = clOrdId;
            this.origClOrdId = origClOrdId;
            this.symbol = symbol;
            this.side = side;
        }

        public String getClOrdId() {
            return clOrdId;
        }

        public void setClOrdId(String clOrdId) {
            this.clOrdId = clOrdId;
        }

        public String getOrigClOrdId() {
            return origClOrdId;
        }

        public void setOrigClOrdId(String origClOrdId) {
            this.origClOrdId = origClOrdId;
        }

        public String getSymbol() {
            return symbol;
        }

        public void setSymbol(String symbol) {
            this.symbol = symbol;
        }

        public String getSide() {
            return side;
        }

        public void setSide(String side) {
            this.side = side;
        }
    }
}
