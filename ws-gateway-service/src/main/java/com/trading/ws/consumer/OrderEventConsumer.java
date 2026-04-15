package com.trading.ws.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trading.events.KafkaTopics;
import com.trading.events.OrderEvent;
import com.trading.events.ValidatedOrderEvent;
import com.trading.ws.store.MarketStateStore;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/**
 * Kafka listener for OrderEvent messages from FIX Gateway.
 * Broadcasts received orders to all WebSocket clients so UI updates in
 * real-time.
 */
@Slf4j
@Component
public class OrderEventConsumer {

    @Autowired
    private MarketStateStore marketStateStore;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * Consume order events and broadcast to WebSocket clients.
     * New orders from FIX → Kafka orders.new → WS Gateway → WebSocket → UI
     */
    @KafkaListener(topics = KafkaTopics.ORDERS_NEW, groupId = "ws-gateway-group")
    public void consumeNewOrder(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        try {
            OrderEvent order = objectMapper.convertValue(record.value(), OrderEvent.class);

            log.debug("Received order event: clOrdId={}, symbol={}, qty={}",
                    order.getClOrdId(), order.getSymbol(), order.getQuantity());

            // Store in market state for catch-up
            marketStateStore.addOrder(order);

            // Broadcast to all connected WebSocket clients on /topic/orders
            messagingTemplate.convertAndSend("/topic/orders", order);

            // Also broadcast to /topic/trades for Live Blotter compatibility
            messagingTemplate.convertAndSend("/topic/trades", order);

            log.info("✓ BROADCAST ORDER {} {} {} shares @ ${} to UI clients",
                    order.getClOrdId(),
                    (order.getSide() == 1 ? "BUY" : "SELL"),
                    order.getQuantity(),
                    order.getPrice());

            ack.acknowledge();
        } catch (Exception e) {
            log.error("Error consuming order event", e);
            ack.acknowledge(); // Ack to avoid infinite retry loop
        }
    }

    /**
     * Consume validated orders
     */
    @KafkaListener(topics = KafkaTopics.ORDERS_VALIDATED, groupId = "ws-gateway-group")
    public void consumeValidatedOrder(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        try {
            ValidatedOrderEvent order = objectMapper.convertValue(record.value(), ValidatedOrderEvent.class);

            log.debug("Received validated order event: clOrdId={}, symbol={}",
                    order.getClOrdId(), order.getSymbol());

            // Broadcast updated order status to WebSocket clients
            messagingTemplate.convertAndSend("/topic/orders/validated", order);
            messagingTemplate.convertAndSend("/topic/trades", order);

            log.info("✓ BROADCAST VALIDATED ORDER {} to UI clients", order.getClOrdId());

            ack.acknowledge();
        } catch (Exception e) {
            log.error("Error consuming validated order event", e);
            ack.acknowledge(); // Ack to avoid infinite retry loop
        }
    }
}
