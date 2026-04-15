package com.trading.pricing.service;

import com.trading.events.KafkaTopics;
import com.trading.events.MarketDataEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Market data file poller.
 * Polls market-data.csv every 30 seconds and publishes updates to market.data
 * Kafka topic.
 * Stores latest quotes in in-memory cache for subscriptions.
 */
@Slf4j
@Component
public class MarketDataPoller {

    private final KafkaTemplate<String, MarketDataEvent> kafkaTemplate;

    /**
     * In-memory store of latest quotes: symbol -> MarketDataEvent
     */
    private final ConcurrentHashMap<String, MarketDataEvent> latestQuotes = new ConcurrentHashMap<>();

    /**
     * File path to market data CSV
     */
    private static final String MARKET_DATA_FILE = "market-data.csv";

    /**
     * Polling interval: 30 seconds
     */
    private static final long POLLING_INTERVAL_MS = 30000;

    /**
     * Throttle counter for logging (log every 6 polls = 3 minutes)
     */
    private volatile int pollCount = 0;

    public MarketDataPoller(KafkaTemplate<String, MarketDataEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Poll market data file every 30 seconds.
     * Reads CSV, parses quotes, and publishes to Kafka.
     */
    @Scheduled(fixedDelay = POLLING_INTERVAL_MS)
    public void pollMarketData() {
        try {
            Path filePath = Paths.get(MARKET_DATA_FILE);
            if (!Files.exists(filePath)) {
                log.warn("Market data file not found: {}", MARKET_DATA_FILE);
                return;
            }

            var lines = Files.readAllLines(filePath);
            int symbolCount = 0;

            // Skip header (first line)
            for (int i = 1; i < lines.size(); i++) {
                String line = lines.get(i).trim();
                if (line.isEmpty()) {
                    continue;
                }

                try {
                    MarketDataEvent event = parseMarketDataLine(line);
                    if (event != null) {
                        // Store in cache
                        latestQuotes.put(event.getSymbol(), event);

                        // Publish to Kafka
                        kafkaTemplate.send(KafkaTopics.MARKET_DATA, event.getSymbol(), event);
                        symbolCount++;

                        log.debug("Published market data: symbol={} bid={} ask={} last={}",
                                event.getSymbol(), event.getBid(), event.getAsk(), event.getLast());
                    }
                } catch (Exception e) {
                    log.warn("Error parsing market data line: {}", line, e);
                }
            }

            // Log polling activity (every 6 polls = 3 minutes)
            pollCount++;
            if (pollCount % 6 == 0) {
                log.info("Market data refreshed: {} symbols loaded (poll #{})",
                        symbolCount, pollCount / 6);
            }

        } catch (IOException e) {
            log.error("Error reading market data file: {}", MARKET_DATA_FILE, e);
        }
    }

    /**
     * Parse a CSV line into MarketDataEvent.
     * Format: symbol,bid,ask,last,close
     * 
     * @param line CSV line
     * @return MarketDataEvent or null if parsing fails
     */
    private MarketDataEvent parseMarketDataLine(String line) {
        String[] fields = line.split(",");
        if (fields.length != 5) {
            log.debug("Invalid CSV format (expected 5 fields): {}", line);
            return null;
        }

        try {
            String symbol = fields[0].trim();
            BigDecimal bid = new BigDecimal(fields[1].trim());
            BigDecimal ask = new BigDecimal(fields[2].trim());
            BigDecimal last = new BigDecimal(fields[3].trim());
            BigDecimal close = new BigDecimal(fields[4].trim());

            // Calculate mid-market price
            BigDecimal mid = bid.add(ask).divide(BigDecimal.valueOf(2), BigDecimal.ROUND_HALF_UP);

            MarketDataEvent event = new MarketDataEvent();
            event.setEventType("MARKET_DATA");
            event.setEventId(java.util.UUID.randomUUID().toString());
            event.setEventTime(Instant.now().toString());
            event.setSymbol(symbol);
            event.setBid(bid);
            event.setAsk(ask);
            event.setLast(last);
            event.setClose(close);
            event.setMid(mid);
            event.setUpdatedAt(Instant.now().toString());

            return event;
        } catch (NumberFormatException e) {
            log.debug("Error parsing numbers from CSV: {}", line, e);
            return null;
        }
    }

    /**
     * Get the latest quote for a symbol (from cache).
     * 
     * @param symbol the trading symbol
     * @return MarketDataEvent or null
     */
    public MarketDataEvent getLatestQuote(String symbol) {
        return latestQuotes.get(symbol);
    }

    /**
     * Get all cached quotes (for subscriptions).
     * 
     * @return ConcurrentHashMap of all cached quotes
     */
    public ConcurrentHashMap<String, MarketDataEvent> getAllQuotes() {
        return new ConcurrentHashMap<>(latestQuotes);
    }

    /**
     * Get count of symbols in cache.
     */
    public int getSymbolCount() {
        return latestQuotes.size();
    }
}
