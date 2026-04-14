package com.trading.ws.consumer;

import com.trading.events.KafkaTopics;
import com.trading.events.OptionPriceEvent;
import com.trading.ws.store.MarketStateStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/**
 * Kafka listener for OptionPriceEvent messages.
 * Broadcasts received option prices to all WebSocket clients and stores latest
 * per contract.
 */
@Slf4j
@Component
public class OptionEventConsumer {

    @Autowired
    private MarketStateStore marketStateStore;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    /**
     * Consume option price events and broadcast to WebSocket clients.
     */
    @KafkaListener(topics = KafkaTopics.OPTIONS_PRICED, groupId = "ws-gateway-group")
    public void consumeOptionPrice(OptionPriceEvent optionPrice) {
        try {
            log.debug("Received option price event: {}", optionPrice.getContractId());

            // Store latest price per contract in market state
            marketStateStore.updateOptionPrice(optionPrice);

            // Broadcast to all connected WebSocket clients
            messagingTemplate.convertAndSend("/topic/options", optionPrice);

            log.info("BROADCAST OPTION PRICE {} = {} to UI clients",
                    optionPrice.getContractId(), optionPrice.getSpotPrice());

        } catch (Exception e) {
            log.error("Error processing option price event", e);
        }
    }
}
