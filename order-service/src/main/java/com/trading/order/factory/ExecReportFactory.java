package com.trading.order.factory;

import com.trading.events.ExecutionReportEvent;
import com.trading.order.domain.Order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Factory for creating ExecutionReportEvent instances.
 * Builds execution acknowledgments for all order operations.
 */
public class ExecReportFactory {

    /**
     * Build an execution report for a new order acknowledgment (execType='0' New).
     *
     * @param order the newly created order
     * @return ExecutionReportEvent with cumQty=0, leavesQty=quantity
     */
    public static ExecutionReportEvent newAck(Order order) {
        var event = new ExecutionReportEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setEventTime(Instant.now().toString());
        event.setEventType("EXEC_REPORT");
        event.setClOrdId(order.getClOrdId());
        event.setOrderId(order.getOrderId());
        event.setExecId(UUID.randomUUID().toString());
        event.setExecType('0'); // 0 = New
        event.setOrdStatus('0'); // 0 = New
        event.setCumQty(BigDecimal.ZERO);
        event.setLeavesQty(order.getQuantity());
        event.setLastQty(BigDecimal.ZERO);
        event.setLastPx(BigDecimal.ZERO);
        event.setSymbol(order.getSymbol());
        event.setSide(order.getSide());
        event.setOrderQty(order.getQuantity());
        event.setPrice(order.getPrice());
        return event;
    }

    /**
     * Build an execution report for a cancel acknowledgment (execType='4'
     * Canceled).
     *
     * @param order the order being cancelled
     * @return ExecutionReportEvent with execType='4' (Cancelled)
     */
    public static ExecutionReportEvent cancelAck(Order order) {
        var event = new ExecutionReportEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setEventTime(Instant.now().toString());
        event.setEventType("EXEC_REPORT");
        event.setClOrdId(order.getClOrdId());
        event.setOrderId(order.getOrderId());
        event.setExecId(UUID.randomUUID().toString());
        event.setExecType('4'); // 4 = Cancelled
        event.setOrdStatus('4'); // 4 = Cancelled
        event.setCumQty(order.getFilledQty() != null ? order.getFilledQty() : BigDecimal.ZERO);
        event.setLeavesQty(BigDecimal.ZERO);
        event.setLastQty(BigDecimal.ZERO);
        event.setLastPx(BigDecimal.ZERO);
        event.setSymbol(order.getSymbol());
        event.setSide(order.getSide());
        event.setOrderQty(order.getQuantity());
        event.setPrice(order.getPrice());
        return event;
    }

    /**
     * Build an execution report for a replace acknowledgment (execType='5'
     * Replaced).
     *
     * @param order the order being replaced with new quantity/price
     * @return ExecutionReportEvent with execType='5' (Replaced)
     */
    public static ExecutionReportEvent replaceAck(Order order) {
        var event = new ExecutionReportEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setEventTime(Instant.now().toString());
        event.setEventType("EXEC_REPORT");
        event.setClOrdId(order.getClOrdId());
        event.setOrderId(order.getOrderId());
        event.setExecId(UUID.randomUUID().toString());
        event.setExecType('5'); // 5 = Replaced
        event.setOrdStatus('5'); // 5 = Replaced
        event.setCumQty(order.getFilledQty() != null ? order.getFilledQty() : BigDecimal.ZERO);
        event.setLeavesQty(order.getLeavesQty());
        event.setLastQty(BigDecimal.ZERO);
        event.setLastPx(BigDecimal.ZERO);
        event.setSymbol(order.getSymbol());
        event.setSide(order.getSide());
        event.setOrderQty(order.getQuantity());
        event.setPrice(order.getPrice());
        return event;
    }

    /**
     * Build an execution report for a cancel rejection (execType='8' Rejected).
     * This overload includes side information for proper FIX protocol responses.
     *
     * @param clOrdId     the client order ID
     * @param origClOrdId the original client order ID (for cancel reference)
     * @param reason      the rejection reason
     * @param side        the side from the original order/request ('1'=Buy,
     *                    '2'=Sell)
     * @return ExecutionReportEvent with execType='8' (Rejected)
     */
    public static ExecutionReportEvent cancelReject(String clOrdId, String origClOrdId, String reason, char side) {
        var event = new ExecutionReportEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setEventTime(Instant.now().toString());
        event.setEventType("EXEC_REPORT");
        event.setClOrdId(origClOrdId);
        event.setOrderId("");
        event.setExecId(UUID.randomUUID().toString());
        event.setExecType('8'); // 8 = Rejected
        event.setOrdStatus('8'); // 8 = Rejected
        event.setCumQty(BigDecimal.ZERO);
        event.setLeavesQty(BigDecimal.ZERO);
        event.setLastQty(BigDecimal.ZERO);
        event.setLastPx(BigDecimal.ZERO);
        event.setRejectReason(reason);
        event.setSymbol("");
        event.setSide(side); // Bug #3 fix: Use actual side instead of '0'
        event.setOrderQty(BigDecimal.ZERO);
        return event;
    }

    /**
     * Build an execution report for a cancel rejection (execType='8' Rejected).
     *
     * @param clOrdId     the client order ID
     * @param origClOrdId the original client order ID (for cancel reference)
     * @param reason      the rejection reason
     * @return ExecutionReportEvent with execType='8' (Rejected)
     * @deprecated Use {@link #cancelReject(String, String, String, char)} instead
     *             to provide side
     */
    @Deprecated
    public static ExecutionReportEvent cancelReject(String clOrdId, String origClOrdId, String reason) {
        var event = new ExecutionReportEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setEventTime(Instant.now().toString());
        event.setEventType("EXEC_REPORT");
        event.setClOrdId(origClOrdId);
        event.setOrderId("");
        event.setExecId(UUID.randomUUID().toString());
        event.setExecType('8'); // 8 = Rejected
        event.setOrdStatus('8'); // 8 = Rejected
        event.setCumQty(BigDecimal.ZERO);
        event.setLeavesQty(BigDecimal.ZERO);
        event.setLastQty(BigDecimal.ZERO);
        event.setLastPx(BigDecimal.ZERO);
        event.setRejectReason(reason);
        event.setSymbol("");
        event.setSide('0'); // neutral/invalid char
        event.setOrderQty(BigDecimal.ZERO);
        return event;
    }
}
