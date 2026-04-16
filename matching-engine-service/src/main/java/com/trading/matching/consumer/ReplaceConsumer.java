package com.trading.matching.consumer;

import com.trading.events.ReplaceRequestEvent;
import com.trading.events.KafkaTopics;
import com.trading.events.TradeEvent;
import com.trading.matching.domain.OrderBook;
import com.trading.matching.registry.OrderBookRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Consumer for replace request events.
 * Replaces order in book and attempts immediate matching.
 */
@Component
public class ReplaceConsumer {

    private static final Logger logger = LoggerFactory.getLogger(ReplaceConsumer.class);

    private final OrderBookRegistry registry;
    private final KafkaTemplate<String, TradeEvent> kafkaTemplate;

    public ReplaceConsumer(OrderBookRegistry registry, KafkaTemplate<String, TradeEvent> kafkaTemplate) {
        this.registry = registry;
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Listen for replace request events from the Order Service.
     *
     * @param event the replace request event
     */
    @KafkaListener(topics = KafkaTopics.MATCHING_ENGINE_REPLACE, groupId = "matching-engine-group")
    public void handleReplaceRequest(ReplaceRequestEvent event) {
        logger.info("Received replace request: clOrdId={}, origClOrdId={}, newQty={}, newPrice={}",
                event.getClOrdId(), event.getOrigClOrdId(), event.getNewQty(), event.getNewPrice());

        try {
            // Get order book for symbol
            OrderBook book = registry.getOrCreate(event.getSymbol());

            // Replace order (changes price and/or quantity, re-inserts at back of queue)
            boolean found = book.replaceOrder(event.getOrderId(), event.getNewPrice(), event.getNewQty());

            if (!found) {
                logger.warn("Order {} not found for replacement", event.getOrderId());
                return;
            }

            logger.info("Order {} replaced successfully", event.getOrderId());

        } catch (Exception e) {
            logger.error("Error processing replace request for order: {}", event.getOrderId(), e);
        }
    }
}
