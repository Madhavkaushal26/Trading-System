package com.trading.order.consumer;

import com.trading.events.OrderEvent;
import com.trading.events.ValidatedOrderEvent;
import com.trading.events.ExecutionReportEvent;
import com.trading.events.OrderRejectEvent;
import com.trading.events.KafkaTopics;
import com.trading.order.domain.Order;
import com.trading.order.repository.OrderRepository;
import com.trading.order.validation.OrderValidationService;
import com.trading.order.factory.ExecReportFactory;
import com.trading.order.persistence.AsyncOrderPersister;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Consumer for new order events from FIX Gateway.
 * Validates, persists, and publishes validation events.
 */
@Component
public class NewOrderConsumer {

        private static final Logger logger = LoggerFactory.getLogger(NewOrderConsumer.class);

        private final OrderValidationService validationService;
        private final AsyncOrderPersister persister;
        private final KafkaTemplate<String, Object> kafkaTemplate;

        public NewOrderConsumer(OrderValidationService validationService,
                        AsyncOrderPersister persister,
                        KafkaTemplate<String, Object> kafkaTemplate) {
                this.validationService = validationService;
                this.persister = persister;
                this.kafkaTemplate = kafkaTemplate;
        }

        /**
         * Listen for new order events on orders.new topic.
         *
         * @param orderEvent the incoming order event
         */
        @KafkaListener(topics = "orders.new", groupId = "order-service-group")
        public void handleNewOrder(OrderEvent orderEvent) {
                logger.info("Received new order: clOrdId={}, symbol={}, quantity={}",
                                orderEvent.getClOrdId(), orderEvent.getSymbol(), orderEvent.getQuantity());

                try {
                        // Validate
                        var validationResult = validationService.validateNew(orderEvent);
                        if (!validationResult.passed()) {
                                logger.warn("Order validation failed: clOrdId={}, reason={}",
                                                orderEvent.getClOrdId(), validationResult.reason());

                                // Publish rejection
                                var reject = new OrderRejectEvent();
                                reject.setEventId(UUID.randomUUID().toString());
                                reject.setEventTime(Instant.now().toString());
                                reject.setEventType("ORDER_REJECTED");
                                reject.setClOrdId(orderEvent.getClOrdId());
                                reject.setReason(validationResult.reason());
                                reject.setCustomerId(orderEvent.getCustomerId());
                                kafkaTemplate.send(KafkaTopics.ORDERS_REJECTED, reject);
                                return;
                        }

                        // Create entity
                        var order = Order.builder()
                                        .orderId(UUID.randomUUID().toString())
                                        .clOrdId(orderEvent.getClOrdId())
                                        .symbol(orderEvent.getSymbol())
                                        .side(orderEvent.getSide())
                                        .price(orderEvent.getPrice())
                                        .quantity(orderEvent.getQuantity())
                                        .cumQty(java.math.BigDecimal.ZERO)
                                        .leavesQty(orderEvent.getQuantity())
                                        .avgPx(java.math.BigDecimal.ZERO)
                                        .status("NEW")
                                        .timestamp(Instant.now())
                                        .build();

                        // CRITICAL FIX: Persist synchronously BEFORE publishing ValidatedOrderEvent
                        // Race condition: if order not in DB when matching engine matches it, execution
                        // service will fail to update order status. Must ensure order exists first.
                        persister.persistSynchronously(order);
                        logger.debug("Order persisted synchronously: orderId={}", order.getOrderId());

                        // Publish validation event
                        var validated = new ValidatedOrderEvent();
                        validated.setEventId(UUID.randomUUID().toString());
                        validated.setEventTime(Instant.now().toString());
                        validated.setEventType("ORDER_VALIDATED");
                        validated.setOrderId(order.getOrderId());
                        validated.setClOrdId(order.getClOrdId());
                        validated.setSymbol(order.getSymbol());
                        validated.setSide(order.getSide());
                        validated.setPrice(order.getPrice());
                        validated.setQuantity(order.getQuantity());
                        kafkaTemplate.send(KafkaTopics.ORDERS_VALIDATED, validated);

                        // Publish exec report acknowledgment
                        var execReport = ExecReportFactory.newAck(order);
                        kafkaTemplate.send(KafkaTopics.EXECUTIONS_ACK, execReport);

                        logger.info("Order processed successfully: orderId={}, clOrdId={}",
                                        order.getOrderId(), order.getClOrdId());

                } catch (Exception e) {
                        logger.error("Error processing new order: clOrdId=" + orderEvent.getClOrdId(), e);
                        var reject = new OrderRejectEvent();
                        reject.setEventId(UUID.randomUUID().toString());
                        reject.setEventTime(Instant.now().toString());
                        reject.setEventType("ORDER_REJECTED");
                        reject.setClOrdId(orderEvent.getClOrdId());
                        reject.setReason("Internal error: " + e.getMessage());
                        reject.setCustomerId(orderEvent.getCustomerId());
                        kafkaTemplate.send(KafkaTopics.ORDERS_REJECTED, reject);
                }
        }
}
