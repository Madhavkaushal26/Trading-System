package com.trading.execution.service;

import com.trading.events.TradeEvent;
import com.trading.events.ExecutionReportEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Helper component to build ExecutionReportEvent from TradeEvent for a specific
 * side.
 * Each TradeEvent produces two execution reports: one for buy side, one for
 * sell side.
 */
@Slf4j
@Component
public class ExecReportBuilder {

    /**
     * Build an ExecutionReportEvent for one side of a trade.
     * 
     * @param trade Trade event with both buy and sell side data
     * @param side  "buy" or "sell" - determines which side's data to use
     * @return ExecutionReportEvent with correct cumQty, leavesQty, execType,
     *         ordStatus, and customerId for routing
     */
    public ExecutionReportEvent buildForSide(TradeEvent trade, String side) {
        boolean isBuy = "buy".equalsIgnoreCase(side);

        // Extract side-specific fields from trade event
        String orderId = isBuy ? trade.getBuyOrderId() : trade.getSellOrderId();
        String clOrdId = isBuy ? trade.getBuyClOrdId() : trade.getSellClOrdId();
        String customerId = isBuy ? trade.getBuyCustomerId() : trade.getSellCustomerId();
        BigDecimal leavesQty = isBuy ? trade.getBuyLeavesQty() : trade.getSellLeavesQty();
        BigDecimal cumQty = isBuy ? trade.getBuyCumQty() : trade.getSellCumQty();

        // Determine execution and order status based on leavesQty
        // Trade executions are always fills: '1' = PartialFill, '2' = Fill (fully
        // filled)
        // Note: NEW ('0') acks are sent by order-service, not from trade events
        char execType;
        char ordStatus;

        if (leavesQty.compareTo(BigDecimal.ZERO) == 0) {
            // Fully filled (leavesQty == 0)
            execType = '2';
            ordStatus = '2';
        } else {
            // Partially filled (0 < leavesQty < orderQty)
            execType = '1';
            ordStatus = '1';
        }

        // Side: '1' = Buy, '2' = Sell
        char sideChar = isBuy ? '1' : '2';

        // Calculate original order quantity (cumQty + leavesQty)
        BigDecimal orderQty = cumQty.add(leavesQty);

        // Build exec ID with side suffix to uniquely identify each side of trade
        String execId = trade.getExecId() + (isBuy ? "-B" : "-S");

        var report = ExecutionReportEvent.builder()
                .clOrdId(clOrdId)
                .orderId(orderId)
                .execId(execId)
                .symbol(trade.getSymbol())
                .side(sideChar)
                .orderQty(orderQty)
                .cumQty(cumQty)
                .leavesQty(leavesQty)
                .lastQty(trade.getExecQty())
                .lastPx(trade.getExecPrice())
                .execType(execType)
                .ordStatus(ordStatus)
                .customerId(customerId)
                .build();

        // Set inherited BaseEvent fields (not part of ExecutionReportEvent builder)
        report.setEventId(UUID.randomUUID().toString());
        report.setEventTime(Instant.now().toString());
        report.setEventType("EXEC_REPORT");

        return report;
    }
}
