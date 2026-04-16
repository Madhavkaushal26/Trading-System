package com.trading.events;

/**
 * Kafka topic constants for all events in the trading system.
 */
public class KafkaTopics {

    private KafkaTopics() {
        // Utility class, prevent instantiation
    }

    /** Topic for new orders from clients */
    public static final String ORDERS_NEW = "orders.new";

    /** Topic for validated orders */
    public static final String ORDERS_VALIDATED = "orders.validated";

    /** Topic for order cancellation requests */
    public static final String ORDERS_CANCEL = "orders.cancel";

    /** Topic for order replacement requests */
    public static final String ORDERS_REPLACE = "orders.replace";

    /** Topic for replace requests to matching engine (internal) */
    public static final String MATCHING_ENGINE_REPLACE = "matching.engine.replace";

    /** Topic for executed trades */
    public static final String TRADES_EXECUTED = "trades.executed";

    /** Topic for execution acknowledgments */
    public static final String EXECUTIONS_ACK = "executions.ack";

    /** Topic for option pricing events */
    public static final String OPTIONS_PRICED = "options.priced";

    /** Topic for rejected orders */
    public static final String ORDERS_REJECTED = "orders.rejected";

    /** Topic for market data quotes from file poller */
    public static final String MARKET_DATA = "market.data";
}
