package com.trading.ws.consumer;

import com.trading.events.KafkaTopics;
import com.trading.events.TradeEvent;
import com.trading.ws.store.MarketStateStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Kafka listener for TradeEvent messages.
 * Broadcasts received trades to all WebSocket clients and stores in market
 * state.
 */
@Slf4j
@Component
public class TradeEventConsumer {

    @Autowired
    private MarketStateStore marketStateStore;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    /**
     * Consume trade events and broadcast to WebSocket clients.
     */
    @KafkaListener(topics = KafkaTopics.TRADES_EXECUTED, groupId = "ws-gateway-group")
    public void consumeTrade(TradeEvent trade) {
        try {
            log.debug("Received trade event: {}", trade.getExecId());

            // Store in market state for catch-up
            marketStateStore.addTrade(trade);

            // Transform TradeEvent to UI-friendly format
            // UI expects: side, quantity, price, timestamp, orderId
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
            // (or use seller ID depending on what makes sense for UI)
            uiTrade.put("orderId", trade.getBuyOrderId());
            uiTrade.put("clOrdId", trade.getBuyClOrdId());
            uiTrade.put("side", "BUY"); // This is the buy side that executed

            // Include order book positions
            uiTrade.put("buyOrderId", trade.getBuyOrderId());
            uiTrade.put("sellOrderId", trade.getSellOrderId());
            uiTrade.put("buyLeavesQty", trade.getBuyLeavesQty() != null ? trade.getBuyLeavesQty().doubleValue() : 0);
            uiTrade.put("sellLeavesQty", trade.getSellLeavesQty() != null ? trade.getSellLeavesQty().doubleValue() : 0);

            // Broadcast to all connected WebSocket clients
            messagingTemplate.convertAndSend("/topic/trades", uiTrade);

            log.info("BROADCAST TRADE {} shares of {} @ {} to UI clients",
                    trade.getExecQty(), trade.getSymbol(), trade.getExecPrice());

        } catch (Exception e) {
            log.error("Error processing trade event", e);
        }
    }
}
