package com.trading.order.consumer;

import com.trading.events.ReplaceRequestEvent;
import com.trading.events.ExecutionReportEvent;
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
 * Consumer for replace request events from FIX Gateway.
 * Validates replaceability and updates order quantity/price.
 */
@Component
public class ReplaceConsumer {

    private static final Logger logger = LoggerFactory.getLogger(ReplaceConsumer.class);

    private final OrderRepository orderRepository;
    private final OrderValidationService validationService;
    private final AsyncOrderPersister persister;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public ReplaceConsumer(OrderRepository orderRepository,
            OrderValidationService validationService,
            AsyncOrderPersister persister,
            KafkaTemplate<String, Object> kafkaTemplate) {
        this.orderRepository = orderRepository;
        this.validationService = validationService;
        this.persister = persister;
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Listen for replace request events on orders.replace topic.
     *
     * @param replaceEvent the replace request event
     */
    @KafkaListener(topics = KafkaTopics.ORDERS_REPLACE, groupId = "order-service-group")
    public void handleReplaceRequest(ReplaceRequestEvent replaceEvent) {
        logger.info("Received replace request: clOrdId={}, origClOrdId={}, newQty={}",
                replaceEvent.getClOrdId(), replaceEvent.getOrigClOrdId(), replaceEvent.getNewQty());

        try {
            // Look up the original order by origClOrdId
            var orderOpt = orderRepository.findByClOrdId(replaceEvent.getOrigClOrdId());
            if (orderOpt.isEmpty()) {
                logger.warn("Original order not found: origClOrdId={}", replaceEvent.getOrigClOrdId());
                // Send rejection
                var execReport = new ExecutionReportEvent();
                execReport.setEventId(UUID.randomUUID().toString());
                execReport.setEventTime(Instant.now().toString());
                execReport.setEventType("EXEC_REPORT");
                execReport.setClOrdId(replaceEvent.getOrigClOrdId());
                execReport.setOrderId("NOT_FOUND");
                execReport.setExecId(UUID.randomUUID().toString());
                execReport.setExecType('8'); // 8 = Rejected
                execReport.setOrdStatus('8'); // 8 = Rejected
                execReport.setCumQty(java.math.BigDecimal.ZERO);
                execReport.setLeavesQty(java.math.BigDecimal.ZERO);
                execReport.setLastQty(java.math.BigDecimal.ZERO);
                execReport.setLastPx(java.math.BigDecimal.ZERO);
                execReport.setRejectReason("Order not found");
                execReport.setSymbol("");
                execReport.setSide('0');
                execReport.setOrderQty(java.math.BigDecimal.ZERO);
                kafkaTemplate.send(KafkaTopics.EXECUTIONS_ACK, execReport);
                return;
            }

            var order = orderOpt.get();

            // Validate
            var validationResult = validationService.validateReplace(order, replaceEvent);
            if (!validationResult.passed()) {
                logger.warn("Replace validation failed: orderId={}, reason={}",
                        order.getOrderId(), validationResult.reason());
                // Send rejection
                var execReport = new ExecutionReportEvent();
                execReport.setEventId(UUID.randomUUID().toString());
                execReport.setEventTime(Instant.now().toString());
                execReport.setEventType("EXEC_REPORT");
                execReport.setClOrdId(order.getClOrdId());
                execReport.setOrderId(order.getOrderId());
                execReport.setExecId(UUID.randomUUID().toString());
                execReport.setExecType('8'); // 8 = Rejected
                execReport.setOrdStatus('8'); // 8 = Rejected
                execReport.setCumQty(order.getFilledQty() != null ? order.getFilledQty() : java.math.BigDecimal.ZERO);
                execReport.setLeavesQty(order.getLeavesQty());
                execReport.setLastQty(java.math.BigDecimal.ZERO);
                execReport.setLastPx(java.math.BigDecimal.ZERO);
                execReport.setRejectReason(validationResult.reason());
                execReport.setSymbol(order.getSymbol());
                execReport.setSide(order.getSide());
                execReport.setOrderQty(order.getQuantity());
                execReport.setPrice(order.getPrice());
                kafkaTemplate.send(KafkaTopics.EXECUTIONS_ACK, execReport);
                return;
            }

            // Update order with new quantity and price
            order.setQuantity(replaceEvent.getNewQty());
            // Bug #10 fix: When quantity changes, leavesQty = new quantity - filled
            // quantity
            BigDecimal filledQty = order.getFilledQty() != null ? order.getFilledQty() : BigDecimal.ZERO;
            order.setLeavesQty(replaceEvent.getNewQty().subtract(filledQty));
            if (replaceEvent.getNewPrice() != null) {
                order.setPrice(replaceEvent.getNewPrice());
            }
            order.setClOrdId(replaceEvent.getClOrdId()); // Update to new ClOrdId

            // Persist updated order
            persister.enqueue(order);

            // CRITICAL FIX: Publish ReplaceRequestEvent to matching engine BEFORE ACK
            // so order book gets updated and order loses time priority (moved to back)
            // Must use same event as received to preserve orderId for matching engine to
            // find
            var replaceEvent2 = new ReplaceRequestEvent();
            replaceEvent2.setEventId(replaceEvent.getEventId());
            replaceEvent2.setEventTime(replaceEvent.getEventTime());
            replaceEvent2.setEventType(replaceEvent.getEventType());
            replaceEvent2.setSymbol(order.getSymbol());
            replaceEvent2.setOrderId(order.getOrderId()); // Use original orderId
            replaceEvent2.setClOrdId(replaceEvent.getClOrdId());
            replaceEvent2.setOrigClOrdId(replaceEvent.getOrigClOrdId());
            replaceEvent2.setNewQty(replaceEvent.getNewQty());
            replaceEvent2.setNewPrice(replaceEvent.getNewPrice());
            kafkaTemplate.send(KafkaTopics.MATCHING_ENGINE_REPLACE, replaceEvent2);
            logger.debug("Published ReplaceRequestEvent to matching engine for order {}", order.getOrderId());

            // Publish replace acknowledgment
            var execReport = ExecReportFactory.replaceAck(order);
            kafkaTemplate.send(KafkaTopics.EXECUTIONS_ACK, execReport);

            logger.info("Replace processed successfully: orderId={}, newClOrdId={}, newQty={}",
                    order.getOrderId(), order.getClOrdId(), order.getQuantity());

        } catch (Exception e) {
            logger.error("Error processing replace request: origClOrdId=" + replaceEvent.getOrigClOrdId(), e);
        }
    }
}
