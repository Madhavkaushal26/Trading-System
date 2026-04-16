package com.trading.matching;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Matching Engine Service main application.
 *
 * In-memory order matching engine that:
 * - Consumes validated orders from orders.validated topic
 * - Maintains per-symbol order books (bids/asks with price and time priority)
 * - Matches orders greedily across price levels
 * - Produces TradeEvent for every execution to trades.executed topic
 * - Handles order cancellations and replacements
 * - Holds unmatched market orders in pending queues
 *
 * Now with order bootstrap: loads historical NEW orders from database on
 * startup
 * to enable matching against existing unmatched orders
 *
 * Listens on: http://localhost:8082
 * Kafka: localhost:9092
 * Database: PostgreSQL trading_system (for order bootstrap only)
 */
@SpringBootApplication
@EnableJpaRepositories(basePackages = "com.trading.matching.repository")
@ComponentScan(basePackages = { "com.trading.matching", "com.trading.events" })
public class MatchingEngineApplication {

    public static void main(String[] args) {
        // Set timezone to UTC to avoid PostgreSQL timezone conflicts on Windows
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(MatchingEngineApplication.class, args);
    }
}
