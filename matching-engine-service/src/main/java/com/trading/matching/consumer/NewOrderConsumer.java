package com.trading.matching.consumer;

import com.trading.events.ValidatedOrderEvent;
import com.trading.events.KafkaTopics;
import com.trading.events.TradeEvent;
import com.trading.matching.domain.BookOrder;
import com.trading.matching.domain.OrderBook;
import com.trading.matching.registry.OrderBookRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Consumer for validated order events.
 * Builds BookOrder and attempts matching against the order book.
 */
@Component
public class NewOrderConsumer {

    private static final Logger logger = LoggerFactory.getLogger(NewOrderConsumer.class);

    private final OrderBookRegistry registry;
    private final KafkaTemplate<String, TradeEvent> kafkaTemplate;

    public NewOrderConsumer(OrderBookRegistry registry, KafkaTemplate<String, TradeEvent> kafkaTemplate) {
        this.registry = registry;
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Listen for validated order events from the Order Service.
     *
     * @param event the validated order event
     */
    @KafkaListener(topics = KafkaTopics.ORDERS_VALIDATED, groupId = "matching-engine-group")
    public void handleValidatedOrder(ValidatedOrderEvent event) {
        logger.info("Received validated order: clOrdId={}, symbol={}, qty={}, side={}",
                event.getClOrdId(), event.getSymbol(), event.getQuantity(), event.getSide());

        try {
            // Build internal BookOrder from event
            BookOrder bookOrder = BookOrder.builder()
                    .orderId(event.getOrderId())
                    .clOrdId(event.getClOrdId())
                    .symbol(event.getSymbol())
                    .side(event.getSide())
                    .ordType(event.getOrdType())
                    .price(event.getPrice())
                    .remainingQty(event.getQuantity())
                    .originalQty(event.getQuantity())
                    .arrivedAt(Instant.now())
                    .build();

            // Get or create order book for symbol
            OrderBook book = registry.getOrCreate(event.getSymbol());

            // Attempt matching
            List<TradeEvent> trades = book.match(bookOrder);

            // Publish all trades
            for (TradeEvent trade : trades) {
                kafkaTemplate.send(KafkaTopics.TRADES_EXECUTED, event.getSymbol(), trade);
                logger.info("Published trade: buy={}, sell={}, qty={}, price={}",
                        trade.getBuyOrderId(), trade.getSellOrderId(),
                        trade.getExecQty(), trade.getExecPrice());
            }

            if (trades.isEmpty()) {
                logger.debug("Order {} added to book, no immediate matches", event.getOrderId());
            }

        } catch (Exception e) {
            logger.error("Error processing validated order: {}", event.getOrderId(), e);
        }
    }
}
