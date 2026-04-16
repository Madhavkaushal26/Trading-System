package com.trading.events;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Event published when two orders execute and create a trade.
 * eventType = "TRADE_EXECUTED"
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class TradeEvent extends BaseEvent {

    /** Execution ID */
    private String execId;

    /** Buy order ID */
    private String buyOrderId;

    /** Buy order's client order ID */
    private String buyClOrdId;

    /** Sell order ID */
    private String sellOrderId;

    /** Sell order's client order ID */
    private String sellClOrdId;

    /** Trading symbol */
    private String symbol;

    /** Execution price */
    private BigDecimal execPrice;

    /** Execution quantity */
    private BigDecimal execQty;

    /** Buy order leaves quantity (remaining unfilled) */
    private BigDecimal buyLeavesQty;

    /** Buy order cumulative filled quantity */
    private BigDecimal buyCumQty;

    /** Sell order leaves quantity (remaining unfilled) */
    private BigDecimal sellLeavesQty;

    /** Sell order cumulative filled quantity */
    private BigDecimal sellCumQty;

    /** Customer ID for buy side (to route execution report back to buyer) */
    private String buyCustomerId;

    /** Customer ID for sell side (to route execution report back to seller) */
    private String sellCustomerId;

    /**
     * When the trade was matched (as String, e.g. "2026-04-14T08:02:28.123456Z")
     */
    private String matchedAt;

    @Builder.Default
    private String eventType = "TRADE_EXECUTED";
}
