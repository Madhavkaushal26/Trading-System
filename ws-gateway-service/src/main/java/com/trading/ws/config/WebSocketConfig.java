package com.trading.ws.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocket and STOMP configuration.
 * Configures STOMP endpoints for client connections and message broker routing.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    /**
     * Configure the message broker to route STOMP destinations.
     */
    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // Enable simple in-memory broker for client subscriptions
        config.enableSimpleBroker("/topic");

        // Set application destination prefix for client-to-server messages
        config.setApplicationDestinationPrefixes("/app");
    }

    /**
     * Register STOMP endpoints and configure WebSocket transports.
     */
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Register /ws endpoint with SockJS fallback for browsers without WebSocket
        // support
        registry.addEndpoint("/ws")
                .setAllowedOrigins(
                        "http://localhost:4200", // Angular dev server
                        "http://localhost:3000", // Node dev server
                        "http://127.0.0.1:4200",
                        "http://127.0.0.1:3000")
                .withSockJS();
    }
}
