package com.trading.matching.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Internal representation of an order on the order book.
 * This is NOT a JPA entity - it exists only in memory.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookOrder {

    /** Internal order ID (set by order service) */
    private String orderId;

    /** Client order ID (from FIX) */
    private String clOrdId;

    /** Trading symbol (e.g., AAPL, BTC) */
    private String symbol;

    /** Side: '1' = Buy, '2' = Sell */
    private char side;

    /** Order type: '1' = Market, '2' = Limit */
    private char ordType;

    /** Limit price (null for market orders) */
    private BigDecimal price;

    /** Quantity not yet filled */
    private BigDecimal remainingQty;

    /** Original quantity when order entered the book */
    private BigDecimal originalQty;

    /** Timestamp when order was inserted into the book (for time priority) */
    private Instant arrivedAt;

    /**
     * Calculate cumulative filled quantity.
     * This is the portion that has been matched.
     *
     * @return originalQty - remainingQty
     */
    public BigDecimal getCumQty() {
        if (originalQty == null || remainingQty == null) {
            return BigDecimal.ZERO;
        }
        return originalQty.subtract(remainingQty);
    }
}
