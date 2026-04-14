package com.trading.ws.consumer;

import com.trading.events.KafkaTopics;
import com.trading.events.TradeEvent;
import com.trading.ws.store.MarketStateStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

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

            // Broadcast to all connected WebSocket clients
            messagingTemplate.convertAndSend("/topic/trades", trade);

            log.info("BROADCAST TRADE {} shares of {} @ {} to UI clients",
                    trade.getExecQty(), trade.getSymbol(), trade.getExecPrice());

        } catch (Exception e) {
            log.error("Error processing trade event", e);
        }
    }
}
