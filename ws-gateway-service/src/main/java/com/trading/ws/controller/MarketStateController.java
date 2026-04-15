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

import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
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

            // Transform trades to UI-friendly format (same as live events)
            List<Map<String, Object>> transformedTrades = new ArrayList<>();
            for (TradeEvent trade : recentTrades) {
                Map<String, Object> uiTrade = new HashMap<>();
                uiTrade.put("eventId", trade.getEventId());
                uiTrade.put("eventTime", trade.getEventTime());
                uiTrade.put("eventType", trade.getEventType());
                uiTrade.put("execId", trade.getExecId());
                uiTrade.put("symbol", trade.getSymbol());

                // Map execution fields
                uiTrade.put("quantity", trade.getExecQty() != null ? trade.getExecQty().doubleValue() : 0);
                uiTrade.put("price", trade.getExecPrice() != null ? trade.getExecPrice().doubleValue() : 0);
                uiTrade.put("timestamp", trade.getMatchedAt() != null ? trade.getMatchedAt() : trade.getEventTime());

                // For display: show buyer order ID and mark as BUY execution
                uiTrade.put("orderId", trade.getBuyOrderId());
                uiTrade.put("clOrdId", trade.getBuyClOrdId());
                uiTrade.put("side", "BUY");

                // Include order book positions
                uiTrade.put("buyOrderId", trade.getBuyOrderId());
                uiTrade.put("sellOrderId", trade.getSellOrderId());
                uiTrade.put("buyLeavesQty",
                        trade.getBuyLeavesQty() != null ? trade.getBuyLeavesQty().doubleValue() : 0);
                uiTrade.put("sellLeavesQty",
                        trade.getSellLeavesQty() != null ? trade.getSellLeavesQty().doubleValue() : 0);

                transformedTrades.add(uiTrade);
            }

            // Create catch-up payload
            Map<String, Object> catchUpData = new HashMap<>();
            catchUpData.put("type", "CATCH_UP");
            catchUpData.put("trades", transformedTrades);
            catchUpData.put("options", latestOptions.values());

            // Send catch-up data back to specific client (not broadcast)
            // Using sendToUser would require authentication, so we send to /topic/catchup
            // Angular client should subscribe to /topic/catchup to receive this
            messagingTemplate.convertAndSend("/topic/catchup", catchUpData);

            log.info("Sent catch-up data: {} trades, {} option prices",
                    transformedTrades.size(), latestOptions.size());

        } catch (Exception e) {
            log.error("Error handling subscription", e);
        }
    }
}
