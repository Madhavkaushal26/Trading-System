package com.trading.order;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Order Service main application.
 * 
 * Event-driven microservice that:
 * - Consumes new orders from orders.new (from FIX Gateway)
 * - Validates orders against symbol and quantity rules
 * - Persists validated orders to PostgreSQL asynchronously (batched)
 * - Processes cancel requests from orders.cancel
 * - Processes replace requests from orders.replace
 * - Publishes ExecutionReportEvent to executions.ack for FIX Gateway
 * - Publishes ValidatedOrderEvent to orders.validated for matching engine
 * 
 * Listens on: http://localhost:8081
 * Kafka: localhost:9092
 * Database: PostgreSQL localhost:5432/trading_system
 */
@SpringBootApplication
public class OrderServiceApplication {

    public static void main(String[] args) {
        // Set timezone to UTC to avoid PostgreSQL timezone conflicts on Windows
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(OrderServiceApplication.class, args);
    }
}
