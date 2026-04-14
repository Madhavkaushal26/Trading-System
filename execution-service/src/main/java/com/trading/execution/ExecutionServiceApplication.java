package com.trading.execution;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Execution Service Spring Boot application.
 * 
 * Responsible for:
 * - Consuming TradeEvents from Matching Engine
 * - Creating ExecutionReportEvents (one for each side)
 * - Publishing execution reports to clients
 * - Persisting execution records to PostgreSQL
 * - Updating order status in the orders table
 */
@SpringBootApplication
public class ExecutionServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ExecutionServiceApplication.class, args);
    }
}
