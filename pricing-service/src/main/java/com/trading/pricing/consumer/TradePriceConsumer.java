package com.trading.pricing.consumer;

import com.trading.events.KafkaTopics;
import com.trading.events.OptionPriceEvent;
import com.trading.events.TradeEvent;
import com.trading.pricing.config.PricingConfig;
import com.trading.pricing.service.BlackScholes;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Kafka listener for incoming TradeEvents.
 * Calculates option prices using Black-Scholes model.
 * Throttles pricing updates to one per symbol per 100ms.
 * Logs throttling statistics every 60 seconds for observability.
 */
@Slf4j
@Component
public class TradePriceConsumer {

    @Autowired
    private PricingConfig pricingConfig;

    @Autowired
    @Qualifier("optionPriceKafkaTemplate")
    private KafkaTemplate<String, OptionPriceEvent> kafkaTemplate;

    // Throttle: track last pricing time per symbol (100ms minimum between updates)
    private final ConcurrentHashMap<String, Long> lastPricedAt = new ConcurrentHashMap<>();
    private static final long THROTTLE_INTERVAL_MS = 100;

    // Metrics for observability
    private final AtomicLong throttledCount = new AtomicLong(0);
    private final AtomicLong processedCount = new AtomicLong(0);

    /**
     * Consume trade events and calculate option prices.
     */
    @KafkaListener(topics = KafkaTopics.TRADES_EXECUTED, groupId = "pricing-service-group")
    public void onTrade(TradeEvent trade) {
        try {
            // Apply throttle: only price if 100ms+ since last price for this symbol
            long now = System.currentTimeMillis();
            Long lastPrice = lastPricedAt.getOrDefault(trade.getSymbol(), 0L);
            if (now - lastPrice < THROTTLE_INTERVAL_MS) {
                throttledCount.incrementAndGet();
                log.debug("Throttled pricing for {} (last priced {}ms ago)",
                        trade.getSymbol(), now - lastPrice);
                return;
            }

            // Extract spot price from trade
            double spotPrice = trade.getExecPrice().doubleValue();

            // Calculate strike: nearest 10-point strike for realistic contract names
            double strike = Math.round(spotPrice / 10.0) * 10.0;

            // Extract pricing parameters
            double r = pricingConfig.getRiskFreeRate();
            double sigma = pricingConfig.getVolatility();
            double T = pricingConfig.getTimeToExpiry();

            // Calculate option prices
            double callPrice = BlackScholes.callPrice(spotPrice, strike, T, r, sigma);
            double putPrice = BlackScholes.putPrice(spotPrice, strike, T, r, sigma);

            // Create OptionPriceEvent for call option
            String callContractId = trade.getSymbol() + "_" + ((long) strike) + "_CALL";
            var callEvent = new OptionPriceEvent();
            callEvent.setEventId(UUID.randomUUID().toString());
            callEvent.setEventTime(Instant.now().toString());
            callEvent.setCalculatedAt(Instant.now().toString());
            callEvent.setEventType("OPTION_PRICED");
            callEvent.setSymbol(trade.getSymbol());
            callEvent.setContractId(callContractId);
            callEvent.setSpotPrice(BigDecimal.valueOf(spotPrice));
            callEvent.setCallPrice(BigDecimal.valueOf(callPrice));
            callEvent.setPutPrice(BigDecimal.valueOf(0)); // Not relevant for call display

            kafkaTemplate.send(KafkaTopics.OPTIONS_PRICED, callContractId, callEvent);

            // Create OptionPriceEvent for put option
            String putContractId = trade.getSymbol() + "_" + ((long) strike) + "_PUT";
            var putEvent = new OptionPriceEvent();
            putEvent.setEventId(UUID.randomUUID().toString());
            putEvent.setEventTime(Instant.now().toString());
            putEvent.setCalculatedAt(Instant.now().toString());
            putEvent.setEventType("OPTION_PRICED");
            putEvent.setSymbol(trade.getSymbol());
            putEvent.setContractId(putContractId);
            putEvent.setSpotPrice(BigDecimal.valueOf(spotPrice));
            putEvent.setCallPrice(BigDecimal.valueOf(0)); // Not relevant for put display
            putEvent.setPutPrice(BigDecimal.valueOf(putPrice));

            kafkaTemplate.send(KafkaTopics.OPTIONS_PRICED, putContractId, putEvent);

            // Record this pricing
            lastPricedAt.put(trade.getSymbol(), now);
            processedCount.incrementAndGet();

            log.info("PRICED {} spot={} strike={} call={:.2f} put={:.2f}",
                    trade.getSymbol(), spotPrice, strike, callPrice, putPrice);

        } catch (Exception e) {
            log.error("Error processing trade event for pricing", e);
        }
    }

    /**
     * Log pricing throttle statistics every 60 seconds.
     * This provides observability into how often pricing updates are being
     * throttled.
     */
    @Scheduled(fixedDelay = 60000)
    public void logThrottleStats() {
        long throttled = throttledCount.get();
        long processed = processedCount.get();
        long total = throttled + processed;

        if (total > 0) {
            double percentage = (throttled * 100.0) / total;
            log.info("Pricing throttle stats: {} events processed, {} events throttled ({:.1f}%)",
                    processed, throttled, percentage);
            // Reset counters
            throttledCount.set(0);
            processedCount.set(0);
        }
    }
}
