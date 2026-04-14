package com.trading.ws;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * WebSocket Gateway Service Spring Boot application.
 * 
 * Responsible for:
 * - Consuming TradeEvents and OptionPriceEvents from Kafka
 * - Maintaining WebSocket connections from Angular frontend
 * - Broadcasting market events to all connected clients
 * - Providing catch-up data for newly connected clients
 * 
 * STOMP topics:
 * - /topic/trades ← TradeEvent JSON from Matching Engine
 * - /topic/options ← OptionPriceEvent JSON from Pricing Service
 * - /topic/catchup ← Market state snapshot for new connections
 */
@SpringBootApplication
public class WsGatewayServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(WsGatewayServiceApplication.class, args);
    }
}
