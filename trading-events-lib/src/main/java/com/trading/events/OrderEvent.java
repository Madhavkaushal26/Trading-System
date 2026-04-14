package com.trading.events;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Event for new order submissions from a client.
 * eventType = "ORDER_NEW"
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class OrderEvent extends BaseEvent {

    /** Client order ID */
    private String clOrdId;

    /** Trading symbol (e.g., AAPL, GOOG) */
    private String symbol;

    /** Side: '1' = Buy, '2' = Sell */
    private char side;

    /** Order type: '1' = Market, '2' = Limit */
    private char ordType;

    /** Order price, null if market order */
    private BigDecimal price;

    /** Order quantity */
    private BigDecimal quantity;

    /** Customer ID */
    private String customerId;

    @Builder.Default
    private String eventType = "ORDER_NEW";
}
