package com.trading.ws.controller;

import com.trading.events.OptionPriceEvent;
import com.trading.events.TradeEvent;
import com.trading.ws.store.MarketStateStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * STOMP message controller for handling client subscription requests.
 * Provides catch-up functionality by sending recent market state on client
 * connect.
 */
@Slf4j
@Controller
public class MarketStateController {

    @Autowired
    private MarketStateStore marketStateStore;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    /**
     * Handle client subscription request.
     * Returns the current market state (recent trades and latest option prices)
     * to the specific client session.
     * 
     * Called when Angular client sends a subscribe message to /app/subscribe.
     */
    @MessageMapping("/subscribe")
    public void handleSubscribe() {
        try {
            log.info("New client subscription - sending catch-up data");

            // Get current market state
            Deque<TradeEvent> recentTrades = marketStateStore.getRecentTrades();
            Map<String, OptionPriceEvent> latestOptions = marketStateStore.getLatestOptionPrices();

            // Create catch-up payload
            Map<String, Object> catchUpData = new HashMap<>();
            catchUpData.put("type", "CATCH_UP");
            catchUpData.put("trades", recentTrades);
            catchUpData.put("options", latestOptions.values());

            // Send catch-up data back to specific client (not broadcast)
            // Using sendToUser would require authentication, so we send to /topic/catchup
            // Angular client should subscribe to /topic/catchup to receive this
            messagingTemplate.convertAndSend("/topic/catchup", catchUpData);

            log.info("Sent catch-up data: {} trades, {} option prices",
                    recentTrades.size(), latestOptions.size());

        } catch (Exception e) {
            log.error("Error handling subscription", e);
        }
    }
}
