package com.trading.ws.store;

import com.trading.events.OptionPriceEvent;
import com.trading.events.OrderEvent;
import com.trading.events.TradeEvent;
import com.trading.events.MarketDataEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * In-memory market state store.
 * Maintains recent trades, orders, latest option prices, and market data for
 * catch-up functionality.
 */
@Slf4j
@Component
public class MarketStateStore {

    private static final int MAX_RECENT_TRADES = 50;
    private static final int MAX_RECENT_ORDERS = 100;

    private final Object tradesLock = new Object();
    private final Object ordersLock = new Object();
    private final Object optionsLock = new Object();
    private final Object marketDataLock = new Object();

    // Recent trades (last 50) - FIFO queue, oldest discarded when size > 50
    private final Deque<TradeEvent> recentTrades = new ArrayDeque<>();

    // Recent orders (last 100) - FIFO queue for real-time order updates
    private final Deque<OrderEvent> recentOrders = new ArrayDeque<>();

    // Latest option prices per symbol (e.g., "AAPL_150_CALL" -> OptionPriceEvent)
    private final Map<String, OptionPriceEvent> latestOptionPrices = new HashMap<>();

    // Latest market data quotes per symbol (symbol -> MarketDataEvent)
    private final Map<String, MarketDataEvent> latestMarketData = new HashMap<>();

    /**
     * Add or update a trade in the recent trades queue.
     * Evicts oldest trade if queue exceeds 50 entries.
     */
    public void addTrade(TradeEvent trade) {
        synchronized (tradesLock) {
            recentTrades.addLast(trade);
            if (recentTrades.size() > MAX_RECENT_TRADES) {
                TradeEvent evicted = recentTrades.removeFirst();
                log.debug("Evicted oldest trade {}", evicted.getExecId());
            }
        }
    }

    /**
     * Get a copy of all recent trades (for catch-up).
     */
    public Deque<TradeEvent> getRecentTrades() {
        synchronized (tradesLock) {
            return new ArrayDeque<>(recentTrades);
        }
    }

    /**
     * Add or update an order in the recent orders queue.
     * Evicts oldest order if queue exceeds 100 entries.
     */
    public void addOrder(OrderEvent order) {
        synchronized (ordersLock) {
            recentOrders.addLast(order);
            if (recentOrders.size() > MAX_RECENT_ORDERS) {
                OrderEvent evicted = recentOrders.removeFirst();
                log.debug("Evicted oldest order {}", evicted.getClOrdId());
            }
        }
    }

    /**
     * Get a copy of all recent orders (for catch-up).
     */
    public Deque<OrderEvent> getRecentOrders() {
        synchronized (ordersLock) {
            return new ArrayDeque<>(recentOrders);
        }
    }

    /**
     * Update or add latest option price for a symbol.
     */
    public void updateOptionPrice(OptionPriceEvent optionPrice) {
        synchronized (optionsLock) {
            latestOptionPrices.put(optionPrice.getContractId(), optionPrice);
        }
    }

    /**
     * Get a copy of all latest option prices (for catch-up).
     */
    public Map<String, OptionPriceEvent> getLatestOptionPrices() {
        synchronized (optionsLock) {
            return new HashMap<>(latestOptionPrices);
        }
    }

    /**
     * Update or add latest market data quote for a symbol.
     */
    public void updateMarketData(MarketDataEvent marketData) {
        synchronized (marketDataLock) {
            latestMarketData.put(marketData.getSymbol(), marketData);
        }
    }

    /**
     * Get a copy of all latest market data quotes (for catch-up).
     */
    public Map<String, MarketDataEvent> getLatestMarketData() {
        synchronized (marketDataLock) {
            return new HashMap<>(latestMarketData);
        }
    }

    /**
     * Clear all stored state (useful for testing or resets).
     */
    public void clear() {
        synchronized (tradesLock) {
            recentTrades.clear();
        }
        synchronized (ordersLock) {
            recentOrders.clear();
        }
        synchronized (optionsLock) {
            latestOptionPrices.clear();
        }
        synchronized (marketDataLock) {
            latestMarketData.clear();
        }
        log.info("MarketStateStore cleared");
    }

    /**
     * Get store statistics (for monitoring).
     */
    public String getStats() {
        synchronized (tradesLock) {
            synchronized (ordersLock) {
                synchronized (optionsLock) {
                    synchronized (marketDataLock) {
                        return String.format("trades=%d, orders=%d, options=%d, marketData=%d",
                                recentTrades.size(), recentOrders.size(),
                                latestOptionPrices.size(), latestMarketData.size());
                    }
                }
            }
        }
    }
}
