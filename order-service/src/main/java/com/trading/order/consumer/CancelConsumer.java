package com.trading.order.consumer;

import com.trading.events.CancelRequestEvent;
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
 * Consumer for cancel request events from FIX Gateway.
 * Validates cancelability and updates order status.
 */
@Component
public class CancelConsumer {

    private static final Logger logger = LoggerFactory.getLogger(CancelConsumer.class);

    private final OrderRepository orderRepository;
    private final OrderValidationService validationService;
    private final AsyncOrderPersister persister;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public CancelConsumer(OrderRepository orderRepository,
            OrderValidationService validationService,
            AsyncOrderPersister persister,
            KafkaTemplate<String, Object> kafkaTemplate) {
        this.orderRepository = orderRepository;
        this.validationService = validationService;
        this.persister = persister;
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Listen for cancel request events on orders.cancel topic.
     *
     * @param cancelEvent the cancel request event
     */
    @KafkaListener(topics = KafkaTopics.ORDERS_CANCEL, groupId = "order-service-group")
    public void handleCancelRequest(CancelRequestEvent cancelEvent) {
        logger.info("Received cancel request: clOrdId={}, origClOrdId={}",
                cancelEvent.getClOrdId(), cancelEvent.getOrigClOrdId());

        try {
            // Look up the original order by origClOrdId
            var orderOpt = orderRepository.findByClOrdId(cancelEvent.getOrigClOrdId());
            if (orderOpt.isEmpty()) {
                logger.warn("Original order not found: origClOrdId={}", cancelEvent.getOrigClOrdId());
                // Send rejection - order not found
                var execReport = new ExecutionReportEvent();
                execReport.setEventId(UUID.randomUUID().toString());
                execReport.setEventTime(Instant.now().toString());
                execReport.setEventType("EXEC_REPORT");
                execReport.setClOrdId(cancelEvent.getOrigClOrdId());
                execReport.setOrderId("NOT_FOUND");
                execReport.setExecId(UUID.randomUUID().toString());
                execReport.setExecType('8'); // 8 = Rejected
                execReport.setOrdStatus('8'); // 8 = Rejected
                execReport.setCumQty(BigDecimal.ZERO);
                execReport.setLeavesQty(BigDecimal.ZERO);
                execReport.setLastQty(BigDecimal.ZERO);
                execReport.setLastPx(BigDecimal.ZERO);
                execReport.setRejectReason("Order not found");
                execReport.setSymbol("");
                execReport.setSide('0');
                execReport.setOrderQty(BigDecimal.ZERO);
                kafkaTemplate.send(KafkaTopics.EXECUTIONS_ACK, execReport);
                return;
            }

            var order = orderOpt.get();

            // Validate
            var validationResult = validationService.validateCancel(order);
            if (!validationResult.passed()) {
                logger.warn("Cancel validation failed: orderId={}, reason={}",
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
                execReport.setCumQty(order.getFilledQty() != null ? order.getFilledQty() : BigDecimal.ZERO);
                execReport.setLeavesQty(order.getLeavesQty());
                execReport.setLastQty(BigDecimal.ZERO);
                execReport.setLastPx(BigDecimal.ZERO);
                execReport.setRejectReason(validationResult.reason());
                execReport.setSymbol(order.getSymbol());
                execReport.setSide(order.getSide());
                execReport.setOrderQty(order.getQuantity());
                execReport.setPrice(order.getPrice());
                kafkaTemplate.send(KafkaTopics.EXECUTIONS_ACK, execReport);
                return;
            }

            // Update status to CANCELLED
            persister.updateStatus(order.getOrderId(), "CANCELLED", null);

            // Publish cancel acknowledgment
            var execReport = ExecReportFactory.cancelAck(order);
            kafkaTemplate.send(KafkaTopics.EXECUTIONS_ACK, execReport);

            logger.info("Cancel processed successfully: orderId={}, clOrdId={}",
                    order.getOrderId(), order.getClOrdId());

        } catch (Exception e) {
            logger.error("Error processing cancel request: origClOrdId=" + cancelEvent.getOrigClOrdId(), e);
        }
    }
}
