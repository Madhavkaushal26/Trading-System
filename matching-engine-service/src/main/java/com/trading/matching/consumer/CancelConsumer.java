package com.trading.matching.consumer;

import com.trading.events.CancelRequestEvent;
import com.trading.events.KafkaTopics;
import com.trading.matching.domain.OrderBook;
import com.trading.matching.registry.OrderBookRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumer for cancel request events.
 * Removes order from order book if found.
 */
@Component
public class CancelConsumer {

    private static final Logger logger = LoggerFactory.getLogger(CancelConsumer.class);

    private final OrderBookRegistry registry;

    public CancelConsumer(OrderBookRegistry registry) {
        this.registry = registry;
    }

    /**
     * Listen for cancel request events from the Order Service.
     *
     * @param event the cancel request event
     */
    @KafkaListener(topics = KafkaTopics.ORDERS_CANCEL, groupId = "matching-engine-group")
    public void handleCancelRequest(CancelRequestEvent event) {
        logger.info("Received cancel request: clOrdId={}, origClOrdId={}, symbol={}",
                event.getClOrdId(), event.getOrigClOrdId(), event.getSymbol());

        try {
            // Get order book (it may not exist if no orders accepted for this symbol yet)
            OrderBook book = registry.getOrCreate(event.getSymbol());

            // Attempt cancellation
            boolean found = book.cancelOrder(event.getOrderId());

            if (found) {
                logger.info("Order {} cancelled from book", event.getOrderId());
            } else {
                logger.debug("Order {} not found in book - may have been filled", event.getOrderId());
            }

        } catch (Exception e) {
            logger.error("Error processing cancel request for order: {}", event.getOrderId(), e);
        }
    }
}
