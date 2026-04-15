package com.trading.order.cache;

import com.trading.order.domain.Order;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory cache for orders to accelerate cancel/replace lookups.
 * Cache is populated when orders are validated and persisted.
 * Cache entries are invalidated when orders are filled or cancelled.
 * 
 * Performance impact: O(1) lookups instead of database queries on each
 * cancel/replace.
 */
@Slf4j
@Component
public class OrderCache {

    /**
     * Primary index: orderId -> Order
     */
    private final ConcurrentHashMap<String, Order> ordersByOrderId = new ConcurrentHashMap<>();

    /**
     * Secondary index: clOrdId -> Order
     * Useful for FIX protocol where clients reference orders by ClOrdID.
     */
    private final ConcurrentHashMap<String, Order> ordersByClOrdId = new ConcurrentHashMap<>();

    /**
     * Put an order into the cache.
     * Caches by both orderId and clOrdId for fast lookups.
     *
     * @param order the order to cache
     */
    public void put(Order order) {
        if (order == null || order.getOrderId() == null) {
            return;
        }

        ordersByOrderId.put(order.getOrderId(), order);
        if (order.getClOrdId() != null) {
            ordersByClOrdId.put(order.getClOrdId(), order);
        }

        log.debug("Cached order: orderId={} clOrdId={}", order.getOrderId(), order.getClOrdId());
    }

    /**
     * Get an order by orderId (fast O(1) lookup).
     *
     * @param orderId the order ID
     * @return the cached Order or null if not found
     */
    public Order getByOrderId(String orderId) {
        return ordersByOrderId.get(orderId);
    }

    /**
     * Get an order by clOrdId (fast O(1) lookup).
     *
     * @param clOrdId the client order ID
     * @return the cached Order or null if not found
     */
    public Order getByClOrdId(String clOrdId) {
        return ordersByClOrdId.get(clOrdId);
    }

    /**
     * Invalidate (remove) an order from the cache.
     * Called when an order is filled or cancelled to reduce memory usage.
     *
     * @param orderId the order ID to invalidate
     * @return the removed Order (or null if not in cache)
     */
    public Order invalidate(String orderId) {
        Order removed = ordersByOrderId.remove(orderId);
        if (removed != null && removed.getClOrdId() != null) {
            ordersByClOrdId.remove(removed.getClOrdId());
            log.debug("Invalidated order from cache: orderId={} clOrdId={}",
                    orderId, removed.getClOrdId());
        } else if (removed != null) {
            log.debug("Invalidated order from cache: orderId={}", orderId);
        }
        return removed;
    }

    /**
     * Invalidate by clOrdId (useful when we only have client order ID).
     *
     * @param clOrdId the client order ID
     * @return the removed Order (or null if not in cache)
     */
    public Order invalidateByClOrdId(String clOrdId) {
        Order removed = ordersByClOrdId.remove(clOrdId);
        if (removed != null && removed.getOrderId() != null) {
            ordersByOrderId.remove(removed.getOrderId());
            log.debug("Invalidated order by clOrdId: clOrdId={} orderId={}",
                    clOrdId, removed.getOrderId());
        } else if (removed != null) {
            log.debug("Invalidated order by clOrdId: clOrdId={}", clOrdId);
        }
        return removed;
    }

    /**
     * Update an order in both cache indexes.
     * Used when order status changes but orderId stays the same.
     *
     * @param order the updated order
     */
    public void update(Order order) {
        if (order == null || order.getOrderId() == null) {
            return;
        }
        ordersByOrderId.put(order.getOrderId(), order);
        if (order.getClOrdId() != null) {
            ordersByClOrdId.put(order.getClOrdId(), order);
        }
        log.debug("Updated order in cache: orderId={} status={}",
                order.getOrderId(), order.getStatus());
    }

    /**
     * Clear all cached orders.
     * Useful for testing or manual cache reset.
     */
    public void clear() {
        int orderCount = ordersByOrderId.size();
        ordersByOrderId.clear();
        ordersByClOrdId.clear();
        log.info("Cleared order cache ({} orders removed)", orderCount);
    }

    /**
     * Get the number of cached orders.
     *
     * @return cache size
     */
    public int size() {
        return ordersByOrderId.size();
    }

    /**
     * Get cache statistics for monitoring.
     *
     * @return statistics string
     */
    public String getStats() {
        return String.format("OrderCache: %d orders, primaryIndex=%d, secondaryIndex=%d",
                ordersByOrderId.size(), ordersByOrderId.size(), ordersByClOrdId.size());
    }
}
