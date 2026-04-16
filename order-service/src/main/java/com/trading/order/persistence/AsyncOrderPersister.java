package com.trading.order.persistence;

import com.trading.order.domain.Order;
import com.trading.order.repository.OrderRepository;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Asynchronous order persister using batching.
 * Accumulates orders in a queue and batches them to the database:
 * - Flush on 50 orders accumulated
 * - Flush on 200ms timeout
 * - Persists via JpaRepository.saveAll()
 * - Updates via direct JDBC for status changes
 */
@Component
public class AsyncOrderPersister {

    private static final Logger logger = LoggerFactory.getLogger(AsyncOrderPersister.class);
    private static final int BATCH_SIZE = 50;
    private static final long BATCH_TIMEOUT_MS = 200;

    private final OrderRepository orderRepository;
    private final JdbcTemplate jdbcTemplate;
    private final LinkedBlockingQueue<Order> queue = new LinkedBlockingQueue<>();
    private Thread persisterThread;
    private volatile boolean running = true;

    public AsyncOrderPersister(OrderRepository orderRepository, JdbcTemplate jdbcTemplate) {
        this.orderRepository = orderRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Start the background persister thread on initialization.
     */
    @PostConstruct
    public void startPersister() {
        persisterThread = new Thread(this::persistLoop, "AsyncOrderPersisterThread");
        persisterThread.setDaemon(true);
        persisterThread.start();
        logger.info("AsyncOrderPersister started");
    }

    /**
     * Gracefully shutdown the persister thread.
     */
    @PreDestroy
    public void stopPersister() {
        running = false;
        if (persisterThread != null) {
            persisterThread.interrupt();
            try {
                persisterThread.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        logger.info("AsyncOrderPersister stopped");
    }

    /**
     * Enqueue an order for asynchronous persistence.
     *
     * @param order the order to persist
     */
    public void enqueue(Order order) {
        try {
            queue.put(order);
        } catch (InterruptedException e) {
            logger.warn("Interrupted while enqueueing order: " + order.getOrderId());
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Main persist loop: polls queue with timeout, accumulates batch, flushes on
     * size or timeout.
     */
    private void persistLoop() {
        List<Order> batch = new ArrayList<>();

        while (running) {
            try {
                // Poll with timeout
                Order order = queue.poll(BATCH_TIMEOUT_MS, java.util.concurrent.TimeUnit.MILLISECONDS);

                if (order != null) {
                    batch.add(order);
                }

                // Flush if batch is full OR timeout occurred with pending orders
                if (batch.size() >= BATCH_SIZE || (batch.size() > 0 && order == null)) {
                    persistBatch(batch);
                    batch.clear();
                }
            } catch (InterruptedException e) {
                logger.debug("AsyncOrderPersister interrupted");
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                logger.error("Error in persist loop", e);
            }
        }

        // Final flush on shutdown
        if (!batch.isEmpty()) {
            persistBatch(batch);
        }
    }

    /**
     * Persist a batch of orders to database.
     *
     * @param batch list of orders to persist
     */
    private void persistBatch(List<Order> batch) {
        try {
            orderRepository.saveAll(batch);
            logger.debug("Persisted batch of {} orders", batch.size());
        } catch (Exception e) {
            logger.error("Error persisting batch of {} orders", batch.size(), e);
        }
    }

    /**
     * Persist a single order SYNCHRONOUSLY (immediately).
     * Used for critical operations like new order creation where the order must be
     * in the database BEFORE downstream services (matching engine) try to update
     * it.
     * Prevents race condition where matching engine fills orders before they exist
     * in DB.
     * 
     * @param order the order to persist immediately
     */
    public void persistSynchronously(Order order) {
        try {
            orderRepository.save(order);
            logger.info("Order persisted synchronously: orderId={}", order.getOrderId());
        } catch (Exception e) {
            logger.error("Error persisting order synchronously: orderId={}", order.getOrderId(), e);
            throw new RuntimeException("Failed to persist order: " + order.getOrderId(), e);
        }
    }

    /**
     * Update order status and optionally add to filled quantity via direct JDBC.
     * Used for cancel/replace operations to avoid queuing.
     *
     * @param orderId           the order ID
     * @param status            the new status
     * @param additionalFillQty quantity to add to filledQty (null or zero to skip)
     */
    public void updateStatus(String orderId, String status, BigDecimal additionalFillQty) {
        try {
            if (additionalFillQty != null && additionalFillQty.signum() > 0) {
                String sql = "UPDATE orders SET status = ?, filled_qty = filled_qty + ? WHERE order_id = ?";
                jdbcTemplate.update(sql, status, additionalFillQty, orderId);
            } else {
                String sql = "UPDATE orders SET status = ? WHERE order_id = ?";
                jdbcTemplate.update(sql, status, orderId);
            }
            logger.debug("Updated order {} status to {}", orderId, status);
        } catch (Exception e) {
            logger.error("Error updating order {} status", orderId, e);
        }
    }
}
