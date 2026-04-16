package com.trading.events;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Execution Report event - outbound event consumed by FIX Gateway to send
 * ExecutionReports
 * back to MiniFix clients for all event types: acks, fills, cancel acks,
 * replace acks, rejects.
 * eventType = "EXEC_REPORT"
 * 
 * FIX tag mappings documented inline.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ExecutionReportEvent extends BaseEvent {

    /** Tag 11: Current order ID */
    private String clOrdId;

    /** Tag 41: Original order ID (for cancel/replace, else null) */
    private String origClOrdId;

    /** Tag 37: Server order ID */
    private String orderId;

    /** Tag 17: Execution ID */
    private String execId;

    /** Tag 55: Trading symbol */
    private String symbol;

    /** Tag 54: Side ('1' = Buy, '2' = Sell) */
    private char side;

    /** Tag 38: Order quantity */
    private BigDecimal orderQty;

    /** Tag 44: Order price (null for market orders) */
    private BigDecimal price;

    /** Tag 14: Cumulative quantity filled so far */
    private BigDecimal cumQty;

    /** Tag 151: Quantity remaining open */
    private BigDecimal leavesQty;

    /** Tag 32: Quantity just filled (0 for acks) */
    private BigDecimal lastQty;

    /** Tag 31: Price just filled (0 for acks) */
    private BigDecimal lastPx;

    /**
     * Tag 150: Execution type
     * '0' = New
     * '1' = PartialFill
     * '2' = Fill
     * '4' = Canceled
     * '5' = Replaced
     * '8' = Rejected
     */
    private char execType;

    /**
     * Tag 39: Order status
     * '0' = New
     * '1' = PartiallyFilled
     * '2' = Filled
     * '4' = Canceled
     * '5' = Replaced
     * '8' = Rejected
     */
    private char ordStatus;

    /** Human-readable reject reason (null unless rejected) */
    private String rejectReason;

    /** Which FIX session to reply to (set by FIX Gateway) */
    private String sessionTarget;

    /** Customer ID - which client to route this response to */
    private String customerId;

    @Builder.Default
    private String eventType = "EXEC_REPORT";
}
