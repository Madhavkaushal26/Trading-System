package com.trading.events;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * Event for order cancellation requests.
 * eventType = "ORDER_CANCEL"
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class CancelRequestEvent extends BaseEvent {

    /** New order ID for this cancel request */
    private String clOrdId;

    /** Original order ID being canceled */
    private String origClOrdId;

    /** Server order ID */
    private String orderId;

    /** Trading symbol */
    private String symbol;

    /** Side: '1' = Buy, '2' = Sell */
    private char side;

    @Builder.Default
    private String eventType = "ORDER_CANCEL";
}
