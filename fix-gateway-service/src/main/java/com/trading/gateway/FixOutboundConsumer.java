package com.trading.gateway;

import com.trading.events.ExecutionReportEvent;
import com.trading.events.KafkaTopics;
import com.trading.events.OrderRejectEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import quickfix.Session;
import quickfix.SessionID;
import quickfix.field.ClOrdID;
import quickfix.field.CumQty;
import quickfix.field.ExecID;
import quickfix.field.ExecType;
import quickfix.field.LastPx;
import quickfix.field.LastQty;
import quickfix.field.LeavesQty;
import quickfix.field.OrderID;
import quickfix.field.OrdStatus;
import quickfix.field.OrigClOrdID;
import quickfix.field.OrderQty;
import quickfix.field.Price;
import quickfix.field.Side;
import quickfix.field.Symbol;
import quickfix.field.Text;
import quickfix.field.TransactTime;
import quickfix.field.MsgSeqNum;
import quickfix.fix44.ExecutionReport;

import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Consumes ExecutionReportEvent and OrderRejectEvent from Kafka topics.
 * Converts them back to FIX ExecutionReport messages and sends to MiniFix
 * client.
 */
@Slf4j
@Component
public class FixOutboundConsumer {

    private final SessionRegistry sessionRegistry;
    private final FixInboundHandler fixInboundHandler;

    public FixOutboundConsumer(SessionRegistry sessionRegistry, FixInboundHandler fixInboundHandler) {
        this.sessionRegistry = sessionRegistry;
        this.fixInboundHandler = fixInboundHandler;
    }

    /**
     * Consume ExecutionReportEvent from executions.ack topic.
     * Build FIX ExecutionReport and send to MiniFix.
     * If ExecType is 0 (New ack), store the ClOrdId→OrderId mapping.
     * 
     * Synchronizes message sending to prevent sequence number gaps when
     * multiple Kafka consumers process messages concurrently.
     */
    @KafkaListener(topics = KafkaTopics.EXECUTIONS_ACK, groupId = "fix-gateway-group")
    public synchronized void handleExecReport(ExecutionReportEvent event) {
        try {
            log.debug("Consumed ExecutionReportEvent: clOrdId={}, execType={}",
                    event.getClOrdId(), event.getExecType());

            // Build FIX ExecutionReport
            ExecutionReport report = new ExecutionReport();

            // Set mandatory fields
            report.set(new OrderID(event.getOrderId()));
            report.set(new ExecID(event.getExecId()));
            report.set(new ClOrdID(event.getClOrdId()));

            // Set optional OrigClOrdID if present
            if (event.getOrigClOrdId() != null && !event.getOrigClOrdId().isEmpty()) {
                report.set(new OrigClOrdID(event.getOrigClOrdId()));
            }

            // Set symbol, side, and quantities
            report.set(new Symbol(event.getSymbol()));
            report.set(new Side(event.getSide()));

            // Set order quantity if available
            if (event.getOrderQty() != null) {
                report.set(new OrderQty(event.getOrderQty().doubleValue()));
            }

            // Set price if not null
            if (event.getPrice() != null) {
                report.set(new Price(event.getPrice().doubleValue()));
            }

            // Set execution status fields
            report.set(new ExecType(event.getExecType()));
            report.set(new OrdStatus(event.getOrdStatus()));

            // Set quantity fields if available
            if (event.getCumQty() != null) {
                report.set(new CumQty(event.getCumQty().doubleValue()));
            }
            if (event.getLeavesQty() != null) {
                report.set(new LeavesQty(event.getLeavesQty().doubleValue()));
            }
            if (event.getLastQty() != null) {
                report.set(new LastQty(event.getLastQty().doubleValue()));
            }
            if (event.getLastPx() != null) {
                report.set(new LastPx(event.getLastPx().doubleValue()));
            }
            report.set(new TransactTime(LocalDateTime.now(ZoneId.systemDefault())));

            // Set reject reason if present
            if (event.getRejectReason() != null && !event.getRejectReason().isEmpty()) {
                report.set(new Text(event.getRejectReason()));
            }

            // Get target session for this specific customer
            // Route to the client that sent the original order
            String customerId = event.getCustomerId() != null ? event.getCustomerId() : event.getClOrdId();
            SessionID target = sessionRegistry.get(customerId)
                    .orElseThrow(() -> {
                        log.warn("No active FIX session found for customer: {}", customerId);
                        return new IllegalStateException("No FIX session for customer: " + customerId);
                    });

            // Send to target (QuickFIX/J Session.sendToTarget is synchronized internally)
            Session.sendToTarget(report, target);
            log.info("✅ Sent ExecutionReport to FIX: clOrdId={}, execType={}, ordStatus={}, seqNum={}",
                    event.getClOrdId(), event.getExecType(), event.getOrdStatus(),
                    report.getHeader().getField(new quickfix.field.MsgSeqNum()).getValue());

            // If this is a new ack (ExecType='0'), store the ClOrdId→OrderId mapping
            if (event.getExecType() == '0') {
                fixInboundHandler.storeOrderIdMapping(event.getClOrdId(), event.getOrderId());
            }

        } catch (IllegalStateException e) {
            log.warn("Failed to send ExecutionReport: {}", e.getMessage());
        } catch (Exception e) {
            log.error("Error processing ExecutionReportEvent", e);
        }
    }

    /**
     * Consume OrderRejectEvent from orders.rejected topic.
     * Build FIX ExecutionReport with ExecType=8, OrdStatus=8 (Rejected).
     * 
     * Synchronized to prevent concurrent sequence number conflicts.
     */
    @KafkaListener(topics = KafkaTopics.ORDERS_REJECTED, groupId = "fix-gateway-group")
    public synchronized void handleOrderRejected(OrderRejectEvent event) {
        try {
            log.debug("Consumed OrderRejectEvent: clOrdId={}, reason={}",
                    event.getClOrdId(), event.getReason());

            // Build FIX ExecutionReport with rejection status
            ExecutionReport report = new ExecutionReport();

            // Generate an ExecID for the rejection
            report.set(new ExecID("REJECT_" + System.nanoTime()));
            report.set(new ClOrdID(event.getClOrdId()));

            // Set rejection status (ExecType=8, OrdStatus=8)
            report.set(new ExecType('8'));
            report.set(new OrdStatus('8'));

            // Set rejection reason
            report.set(new Text(event.getReason()));
            report.set(new TransactTime(LocalDateTime.now(ZoneId.systemDefault())));

            // Get target session for this specific customer
            // Route to the client that sent the original order
            SessionID target = sessionRegistry.get(event.getCustomerId())
                    .orElseThrow(() -> {
                        log.warn("No active FIX session found for customer: {}", event.getCustomerId());
                        return new IllegalStateException("No FIX session for customer: " + event.getCustomerId());
                    });

            // Send to target
            Session.sendToTarget(report, target);
            log.info("✅ Sent rejection ExecutionReport to FIX: clOrdId={}, reason={}, seqNum={}",
                    event.getClOrdId(), event.getReason(),
                    report.getHeader().getField(new quickfix.field.MsgSeqNum()).getValue());

        } catch (IllegalStateException e) {
            log.warn("Failed to send rejection: {}", e.getMessage());
        } catch (Exception e) {
            log.error("Error processing OrderRejectEvent", e);
        }
    }
}
