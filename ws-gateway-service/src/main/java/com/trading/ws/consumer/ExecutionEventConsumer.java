package com.trading.ws.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trading.events.KafkaTopics;
import com.trading.events.ExecutionReportEvent;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/**
 * Kafka listener for ExecutionReportEvent messages.
 * Broadcasts execution reports (acknowledges, rejections, fills) to connected
 * UI clients.
 * Used for:
 * - New order confirmations
 * - Partial fill updates
 * - Complete fill notifications
 * - Cancel acknowledgments
 * - Reject notifications
 */
@Slf4j
@Component
public class ExecutionEventConsumer {

    private final SimpMessagingTemplate messagingTemplate;
    private final ObjectMapper objectMapper;

    public ExecutionEventConsumer(SimpMessagingTemplate messagingTemplate, ObjectMapper objectMapper) {
        this.messagingTemplate = messagingTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * Consume execution report events and broadcast to WebSocket clients.
     * Maps to /topic/executions for UI clients to receive order status updates.
     */
    @KafkaListener(topics = KafkaTopics.EXECUTIONS_ACK, groupId = "ws-gateway-execution-group")
    public void consumeExecutionReport(ConsumerRecord<String, Object> record, Acknowledgment ack) {
        try {
            ExecutionReportEvent executionReport = objectMapper.convertValue(record.value(), ExecutionReportEvent.class);

            log.debug("Received execution report: orderId={} execType={}",
                    executionReport.getOrderId(), executionReport.getExecType());

            // Broadcast to all connected WebSocket clients on /topic/executions
            messagingTemplate.convertAndSend("/topic/executions", executionReport);

            log.info("BROADCAST EXECUTION orderId={} execType={} status={} to UI clients",
                    executionReport.getOrderId(),
                    executionReport.getExecType(),
                    executionReport.getOrdStatus());

            ack.acknowledge();
        } catch (Exception e) {
            log.error("Error processing execution report event", e);
            ack.acknowledge(); // Ack to avoid infinite retry loop
        }
    }
}
