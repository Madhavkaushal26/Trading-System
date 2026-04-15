package com.trading.events;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Market data event containing bid/ask/close quotes from file poller.
 * Published to market.data Kafka topic by pricing-service.
 * Broadcast to UI clients via /topic/market WebSocket.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MarketDataEvent extends BaseEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * Trading symbol (e.g., GOOG, MSFT, AAPL)
     */
    @JsonProperty("symbol")
    private String symbol;

    /**
     * Current bid price (the highest price a buyer will pay)
     */
    @JsonProperty("bid")
    private BigDecimal bid;

    /**
     * Current ask price (the lowest price a seller will accept)
     */
    @JsonProperty("ask")
    private BigDecimal ask;

    /**
     * Last trade price
     */
    @JsonProperty("last")
    private BigDecimal last;

    /**
     * Previous close price
     */
    @JsonProperty("close")
    private BigDecimal close;

    /**
     * Timestamp when quotes were updated
     */
    @JsonProperty("updatedAt")
    private String updatedAt;

    /**
     * Mid-market price (average of bid and ask)
     * Calculated field for convenience
     */
    @JsonProperty("mid")
    private BigDecimal mid;
}
