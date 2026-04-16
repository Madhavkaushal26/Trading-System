package com.trading.events;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * Event published when an order is rejected during validation or processing.
 * eventType = "ORDER_REJECTED"
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class OrderRejectEvent extends BaseEvent {

    /** Client order ID of the rejected order */
    private String clOrdId;

    /** Human-readable reject reason */
    private String reason;

    /**
     * Customer/Client ID - used by FIX gateway to route response to correct client
     */
    private String customerId;

    @Builder.Default
    private String eventType = "ORDER_REJECTED";
}
