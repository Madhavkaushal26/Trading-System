package com.trading.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * FIX Gateway Service - Spring Boot entry point.
 * Runs on port 9090 and serves as the FIX protocol adapter for the trading
 * system.
 */
@SpringBootApplication
public class FixGatewayServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(FixGatewayServiceApplication.class, args);
    }
}
