package com.trading.matching.registry;

import com.trading.matching.domain.OrderBook;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Registry of order books, one per symbol.
 * Thread-safe singleton factory for OrderBook instances.
 */
@Component
public class OrderBookRegistry {

    private final ConcurrentHashMap<String, OrderBook> books = new ConcurrentHashMap<>();

    /**
     * Get or create an OrderBook for a symbol.
     *
     * @param symbol the trading symbol (e.g., AAPL, BTC)
     * @return the OrderBook for that symbol (newly created if first request)
     */
    public OrderBook getOrCreate(String symbol) {
        return books.computeIfAbsent(symbol, OrderBook::new);
    }
}
