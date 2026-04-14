/**
 * Kafka event POJOs for event-driven trading system.
 * 
 * All events follow a pattern of extending BaseEvent and setting eventType
 * accordingly.
 * JSON serialization uses Jackson with ISO-8601 timestamps for Instant fields.
 */
package com.trading.events;
