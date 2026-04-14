package com.trading.events;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Base event class for all Kafka events in the trading system.
 * All subclasses must set eventType appropriately for their domain.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BaseEvent {

    /** UUID for this event */
    private String eventId;

    /**
     * Event timestamp in ISO-8601 format (as String, e.g.
     * "2026-04-14T08:02:28.123456Z")
     */
    private String eventTime;

    /** Event type identifier (e.g., ORDER_NEW, TRADE_EXECUTED) */
    private String eventType;
}
