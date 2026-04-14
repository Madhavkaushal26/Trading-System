package com.trading.events;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Event for order replacement requests (modify price/quantity).
 * eventType = "ORDER_REPLACE"
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ReplaceRequestEvent extends BaseEvent {

    /** New order ID for this replace request */
    private String clOrdId;

    /** Original order ID being replaced */
    private String origClOrdId;

    /** Server order ID */
    private String orderId;

    /** Trading symbol */
    private String symbol;

    /** Side: '1' = Buy, '2' = Sell */
    private char side;

    /** New price for the order */
    private BigDecimal newPrice;

    /** New quantity for the order */
    private BigDecimal newQty;

    @Builder.Default
    private String eventType = "ORDER_REPLACE";
}
