package com.trading.gateway;

import com.trading.events.CancelRequestEvent;
import com.trading.events.KafkaTopics;
import com.trading.events.OrderEvent;
import com.trading.events.ReplaceRequestEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import quickfix.Application;
import quickfix.FieldNotFound;
import quickfix.IncorrectDataFormat;
import quickfix.IncorrectTagValue;
import quickfix.Message;
import quickfix.RejectLogon;
import quickfix.SessionID;
import quickfix.UnsupportedMessageType;
import quickfix.field.ClOrdID;
import quickfix.field.HeartBtInt;
import quickfix.field.MsgType;
import quickfix.field.OrigClOrdID;
import quickfix.field.OrderQty;
import quickfix.field.OrdType;
import quickfix.field.Price;
import quickfix.field.Side;
import quickfix.field.Symbol;
import quickfix.field.ExecType;
import quickfix.field.OrdStatus;
import quickfix.field.OrderID;
import quickfix.field.LeavesQty;
import quickfix.field.CumQty;
import quickfix.field.AvgPx;
import quickfix.field.ExecID;
import quickfix.Session;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * FIX protocol inbound handler - implements QuickFIX/J Application interface.
 * Converts incoming FIX messages to Kafka events for downstream processing.
 * Maintains mapping of ClOrdId to OrderId for cancel/replace requests.
 */
@Slf4j
@Component
public class FixInboundHandler implements Application {

    private final SessionRegistry sessionRegistry;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    /**
     * Maps ClOrdId → OrderId from past acknowledgments.
     * Used when processing cancel/replace requests.
     */
    private final ConcurrentHashMap<String, String> clOrdIdToOrderId = new ConcurrentHashMap<>();

    public FixInboundHandler(SessionRegistry sessionRegistry,
            KafkaTemplate<String, Object> kafkaTemplate) {
        this.sessionRegistry = sessionRegistry;
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Called when a session is created.
     */
    @Override
    public void onCreate(SessionID sessionId) {
        log.info("FIX session created: {}", sessionId);
    }

    /**
     * Called when a logon is received.
     * Register the session and ensure HeartBtInt is set.
     * Reset outbound sequence number to 1 on new logon.
     */
    @Override
    public void onLogon(SessionID sessionId) {
        sessionRegistry.register(sessionId);
        // Reset outbound sequence numbers on logon - both sides reset to 1
        sessionRegistry.resetOutboundSeqNum(sessionId.getTargetCompID(), 1);
        log.info("LOGON: {} (outbound sequence reset to 1)", sessionId);
    }

    /**
     * Called when a logout occurs.
     * Deregister the session.
     */
    @Override
    public void onLogout(SessionID sessionId) {
        sessionRegistry.deregister(sessionId.getTargetCompID());
        log.info("LOGOUT: {}", sessionId);
    }

    /**
     * Called before sending an administrative message.
     * Ensure Logon has HeartBtInt set to 30.
     */
    @Override
    public void toAdmin(Message message, SessionID sessionId) {
        try {
            if (message.getHeader().getField(new MsgType()).getValue().equals("A")) {
                // Logon message
                message.setField(new HeartBtInt(30));
                log.debug("FIX toAdmin: Set HeartBtInt=30 on Logon");
            }
        } catch (FieldNotFound e) {
            log.warn("Field not found while processing toAdmin message", e);
        }
    }

    /**
     * Called after sending an application message.
     */
    @Override
    public void toApp(Message message, SessionID sessionId) {
        // No pre-processing needed for outbound app messages
    }

    /**
     * Called when an administrative message is received.
     * Handle SequenceReset (35=4) silently, log and return.
     */
    @Override
    public void fromAdmin(Message message, SessionID sessionId)
            throws FieldNotFound, IncorrectDataFormat, IncorrectTagValue, RejectLogon {
        try {
            String msgType = message.getHeader().getField(new MsgType()).getValue();
            if ("4".equals(msgType)) {
                // SequenceReset - log and return
                log.debug("Received SequenceReset: sessionId={}", sessionId);
                return;
            }
            log.debug("Received admin message: msgType={}, sessionId={}", msgType, sessionId);
        } catch (FieldNotFound e) {
            log.warn("MsgType not found in admin message", e);
        }
    }

    /**
     * Called when an application message is received.
     * Route based on MsgType (35):
     * - "D" = NewOrderSingle
     * - "F" = OrderCancelRequest
     * - "G" = OrderCancelReplaceRequest
     */
    @Override
    public void fromApp(Message message, SessionID sessionId)
            throws FieldNotFound, IncorrectDataFormat, IncorrectTagValue, UnsupportedMessageType {
        try {
            String msgType = message.getHeader().getField(new MsgType()).getValue();
            log.info("🔴 [FROMAPP] RECEIVED FIX MESSAGE: msgType={}, sessionId={}", msgType, sessionId);

            switch (msgType) {
                case "D" -> {
                    log.info("🔴 [FROMAPP] → Routing to handleNewOrder (NewOrderSingle)");
                    handleNewOrder(message, sessionId);
                }
                case "F" -> {
                    log.info("🔴 [FROMAPP] → Routing to handleCancelRequest");
                    handleCancelRequest(message, sessionId);
                }
                case "G" -> {
                    log.info("🔴 [FROMAPP] → Routing to handleReplaceRequest");
                    handleReplaceRequest(message, sessionId);
                }
                default -> log.warn("🟡 [FROMAPP] Unhandled message type: {}", msgType);
            }
        } catch (FieldNotFound e) {
            log.error("🔴 [FROMAPP] FieldNotFound: {}", e.getMessage(), e);
        } catch (Exception e) {
            log.error("🔴 [FROMAPP] Unexpected error: {}", e.getMessage(), e);
        }
    }

    /**
     * Handle NewOrderSingle (MsgType=D).
     * Extract FIX fields and produce OrderEvent to orders.new topic.
     */
    private void handleNewOrder(Message message, SessionID sessionId) throws FieldNotFound {
        try {
            log.info("🟠 [HANDLE_NEW_ORDER] Starting handler");

            ClOrdID clOrdId = new ClOrdID();
            Symbol symbol = new Symbol();
            Side side = new Side();
            OrdType ordType = new OrdType();
            OrderQty orderQty = new OrderQty();

            message.getField(clOrdId);
            log.info("🟠 [HANDLE_NEW_ORDER] clOrdId={}", clOrdId.getValue());

            message.getField(symbol);
            log.info("🟠 [HANDLE_NEW_ORDER] symbol={}", symbol.getValue());

            message.getField(side);
            message.getField(ordType);
            message.getField(orderQty);
            log.info("🟠 [HANDLE_NEW_ORDER] side={}, ordType={}, qty={}",
                    side.getValue(), ordType.getValue(), orderQty.getValue());

            // Price is optional (market orders don't have it)
            BigDecimal price = null;
            try {
                Price fixPrice = new Price();
                message.getField(fixPrice);
                price = new BigDecimal(fixPrice.getValue());
                log.info("🟠 [HANDLE_NEW_ORDER] price={}", price);
            } catch (FieldNotFound e) {
                log.debug("🟠 [HANDLE_NEW_ORDER] No price (market order)");
            }

            OrderEvent event = new OrderEvent();
            event.setEventId(UUID.randomUUID().toString());
            event.setEventTime(Instant.now().toString());
            event.setClOrdId(clOrdId.getValue());
            event.setSymbol(symbol.getValue());
            event.setSide(side.getValue());
            event.setOrdType(ordType.getValue());
            event.setPrice(price);
            event.setQuantity(new BigDecimal(orderQty.getValue()));
            event.setCustomerId(sessionId.getTargetCompID());

            log.info("🔵 [HANDLE_NEW_ORDER] Publishing to Kafka topic: {}", KafkaTopics.ORDERS_NEW);
            kafkaTemplate.send(KafkaTopics.ORDERS_NEW, event.getClOrdId(), event)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            log.error("❌ [KAFKA] Publishing FAILED: clOrdId={}, error={}",
                                    clOrdId.getValue(), ex.getMessage(), ex);
                        } else {
                            log.info("✅ [KAFKA] Successfully published: clOrdId={}, partition={}, offset={}",
                                    clOrdId.getValue(),
                                    result.getRecordMetadata().partition(),
                                    result.getRecordMetadata().offset());
                        }
                    });

            log.info("🟢 [HANDLE_NEW_ORDER] Kafka send initiated for clOrdId={}", clOrdId.getValue());

            // Send ExecutionReport ACK back to client immediately
            sendExecutionReportAck(clOrdId.getValue(), (long) orderQty.getValue(), sessionId);
            log.info("🟢 [HANDLE_NEW_ORDER] ExecutionReport ACK sent");

        } catch (Exception e) {
            log.error("❌ [HANDLE_NEW_ORDER] CRITICAL ERROR: {}", e.getMessage(), e);
            throw new RuntimeException("Error in handleNewOrder", e);
        }
    }

    /**
     * Handle OrderCancelRequest (MsgType=F).
     * Extract fields and produce CancelRequestEvent to orders.cancel topic.
     * Attempts to map OrigClOrdID to OrderId; sends event regardless if not found.
     */
    private void handleCancelRequest(Message message, SessionID sessionId) throws FieldNotFound {
        try {
            ClOrdID clOrdId = new ClOrdID();
            OrigClOrdID origClOrdId = new OrigClOrdID();
            Symbol symbol = new Symbol();
            Side side = new Side();

            message.getField(clOrdId);
            message.getField(origClOrdId);
            message.getField(symbol);
            message.getField(side);

            // Look up orderId from local map
            String orderId = clOrdIdToOrderId.get(origClOrdId.getValue());
            if (orderId == null) {
                log.warn("OrderId not found for origClOrdId: {}. Will still send cancel request.",
                        origClOrdId.getValue());
                orderId = ""; // Empty string if not found
            }

            CancelRequestEvent event = new CancelRequestEvent();
            event.setEventId(UUID.randomUUID().toString());
            event.setEventTime(Instant.now().toString());
            event.setClOrdId(clOrdId.getValue());
            event.setOrigClOrdId(origClOrdId.getValue());
            event.setOrderId(orderId);
            event.setSymbol(symbol.getValue());
            event.setSide(side.getValue());

            kafkaTemplate.send(KafkaTopics.ORDERS_CANCEL, event.getClOrdId(), event);
            log.info("FIX→Kafka CANCEL: clOrdId={}, origClOrdId={}, symbol={}",
                    clOrdId.getValue(), origClOrdId.getValue(), symbol.getValue());
        } catch (Exception e) {
            log.error("Error handling OrderCancelRequest", e);
        }
    }

    /**
     * Handle OrderCancelReplaceRequest (MsgType=G).
     * Extract fields including new price/quantity and produce ReplaceRequestEvent.
     */
    private void handleReplaceRequest(Message message, SessionID sessionId) throws FieldNotFound {
        try {
            ClOrdID clOrdId = new ClOrdID();
            OrigClOrdID origClOrdId = new OrigClOrdID();
            Symbol symbol = new Symbol();
            Side side = new Side();
            OrderQty orderQty = new OrderQty();

            message.getField(clOrdId);
            message.getField(origClOrdId);
            message.getField(symbol);
            message.getField(side);
            message.getField(orderQty);

            // Look up orderId
            String orderId = clOrdIdToOrderId.get(origClOrdId.getValue());
            if (orderId == null) {
                log.warn("OrderId not found for origClOrdId: {}. Will still send replace request.",
                        origClOrdId.getValue());
                orderId = "";
            }

            // New price is optional
            BigDecimal newPrice = null;
            try {
                Price fixPrice = new Price();
                message.getField(fixPrice);
                newPrice = new BigDecimal(fixPrice.getValue());
            } catch (FieldNotFound e) {
                log.debug("No price field in ReplaceRequest: clOrdId={}", clOrdId.getValue());
            }

            ReplaceRequestEvent event = new ReplaceRequestEvent();
            event.setEventId(UUID.randomUUID().toString());
            event.setEventTime(Instant.now().toString());
            event.setClOrdId(clOrdId.getValue());
            event.setOrigClOrdId(origClOrdId.getValue());
            event.setOrderId(orderId);
            event.setSymbol(symbol.getValue());
            event.setSide(side.getValue());
            event.setNewPrice(newPrice);
            event.setNewQty(new BigDecimal(orderQty.getValue()));

            kafkaTemplate.send(KafkaTopics.ORDERS_REPLACE, event.getClOrdId(), event);
            log.info("FIX→Kafka REPLACE: clOrdId={}, origClOrdId={}, symbol={}, newQty={}",
                    clOrdId.getValue(), origClOrdId.getValue(), symbol.getValue(), orderQty.getValue());
        } catch (Exception e) {
            log.error("Error handling OrderCancelReplaceRequest", e);
        }
    }

    /**
     * Store the mapping of ClOrdId to OrderId (called by FixOutboundConsumer on
     * ack).
     *
     * @param clOrdId the client order ID
     * @param orderId the server order ID
     */
    public void storeOrderIdMapping(String clOrdId, String orderId) {
        clOrdIdToOrderId.put(clOrdId, orderId);
        log.debug("Stored ClOrdId→OrderId mapping: {} → {}", clOrdId, orderId);
    }

    /**
     * Send ExecutionReport (MsgType=8) acknowledgment back to client.
     * Indicates that the order was received and validated by the gateway.
     * 
     * @param clOrdId   Client Order ID from the NewOrderSingle
     * @param quantity  Order quantity
     * @param sessionId FIX Session to send the report on
     */
    private void sendExecutionReportAck(String clOrdId, long quantity, SessionID sessionId) {
        try {
            // Create ExecutionReport message
            quickfix.fix44.ExecutionReport execReport = new quickfix.fix44.ExecutionReport();
            execReport.setField(new OrderID(UUID.randomUUID().toString()));
            execReport.setField(new ExecID(UUID.randomUUID().toString()));
            execReport.setField(new ClOrdID(clOrdId));
            execReport.setField(new ExecType(ExecType.PENDING_NEW));
            execReport.setField(new OrdStatus(OrdStatus.PENDING_NEW));
            execReport.setField(new Side(Side.BUY)); // Default to BUY
            execReport.setField(new LeavesQty(quantity));
            execReport.setField(new CumQty(0));
            execReport.setField(new AvgPx(0));

            // Attempt to send using Session.sendToTarget
            boolean sent = Session.sendToTarget(execReport, sessionId);
            if (sent) {
                log.info("✓ ExecutionReport ACK sent to {} for clOrdId={}, status=PENDING_NEW, qty={}",
                        sessionId.getTargetCompID(), clOrdId, quantity);
            } else {
                log.warn("Session not found for sending ExecutionReport to {}", sessionId.getTargetCompID());
            }
        } catch (Exception e) {
            log.error("Failed to send ExecutionReport for clOrdId={}: {}", clOrdId, e.getMessage(), e);
        }
    }
}
