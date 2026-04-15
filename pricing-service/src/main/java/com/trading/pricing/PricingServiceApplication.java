package com.trading.pricing;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Pricing Service Spring Boot application.
 * 
 * Responsible for:
 * - Consuming TradeEvents from Matching Engine
 * - Calculating option prices using Black-Scholes model
 * - Publishing OptionPriceEvents to Kafka
 * - Polling market data file every 30 seconds
 * - Computational service (no database, no REST endpoints)
 */
@SpringBootApplication
@EnableScheduling
public class PricingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(PricingServiceApplication.class, args);
    }
}
