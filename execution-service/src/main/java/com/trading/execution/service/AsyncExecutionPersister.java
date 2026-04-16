package com.trading.execution.service;

import com.trading.execution.domain.Execution;
import com.trading.execution.repository.ExecutionRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import javax.sql.DataSource;

/**
 * Asynchronous execution persister that batches database inserts.
 * Uses a queue with background thread that batches up to 50 records or flushes
 * every 200ms.
 * Also handles direct JDBC updates for order status synchronization.
 */
@Slf4j
@Component
public class AsyncExecutionPersister {

    private static final int BATCH_SIZE = 50;
    private static final long FLUSH_INTERVAL_MS = 200;

    @Autowired
    private ExecutionRepository executionRepository;

    @Autowired
    private DataSource dataSource;

    private final LinkedBlockingQueue<Execution> queue = new LinkedBlockingQueue<>();
    private volatile boolean running = true;

    /**
     * Start daemon batch processor thread on component initialization.
     */
    @PostConstruct
    public void startBatchProcessor() {
        Thread processor = new Thread(this::processBatch);
        processor.setName("ExecutionBatchProcessor");
        processor.setDaemon(true);
        processor.start();
        log.info("AsyncExecutionPersister started with batch size {} and flush interval {}ms",
                BATCH_SIZE, FLUSH_INTERVAL_MS);
    }

    /**
     * Enqueue an execution record for asynchronous batched persistence.
     */
    public void enqueue(Execution execution) {
        try {
            queue.put(execution);
        } catch (InterruptedException e) {
            log.error("Interrupted while enqueuing execution", e);
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Background thread: processes queue with batching and periodic flushes.
     */
    private void processBatch() {
        List<Execution> batch = new ArrayList<>();
        long lastFlushTime = System.currentTimeMillis();

        while (running) {
            try {
                long now = System.currentTimeMillis();
                long timeUntilFlush = FLUSH_INTERVAL_MS - (now - lastFlushTime);

                // Wait for item with timeout to ensure periodic flushing
                Execution exec = queue.poll(Math.max(1, timeUntilFlush), java.util.concurrent.TimeUnit.MILLISECONDS);

                if (exec != null) {
                    batch.add(exec);
                }

                // Flush when batch is full or timeout expires
                if (batch.size() >= BATCH_SIZE ||
                        (System.currentTimeMillis() - lastFlushTime >= FLUSH_INTERVAL_MS && !batch.isEmpty())) {

                    flushBatch(batch);
                    batch.clear();
                    lastFlushTime = System.currentTimeMillis();
                }
            } catch (InterruptedException e) {
                log.debug("Batch processor interrupted");
                Thread.currentThread().interrupt();
            }
        }

        // Final flush on shutdown
        if (!batch.isEmpty()) {
            flushBatch(batch);
        }
    }

    /**
     * Flush a batch of executions to the database.
     */
    private void flushBatch(List<Execution> batch) {
        if (batch.isEmpty()) {
            return;
        }

        try {
            executionRepository.saveAll(batch);
            log.debug("Flushed {} execution records", batch.size());
        } catch (Exception e) {
            log.error("Error flushing batch of {} executions", batch.size(), e);
        }
    }

    /**
     * Update order status with filled quantity and leaves quantity.
     * Uses direct JDBC for performance.
     * CRITICAL: Caps cumQty at the original quantity to prevent overbilling.
     * 
     * @param orderId           Order identifier
     * @param additionalFillQty Quantity filled in this execution
     * @param leavesQty         Remaining quantity after this fill (0 = fully
     *                          filled)
     */
    public void updateOrderStatus(String orderId, BigDecimal additionalFillQty, BigDecimal leavesQty) {
        try (Connection conn = dataSource.getConnection()) {
            String status = leavesQty.compareTo(BigDecimal.ZERO) == 0 ? "FILLED" : "PARTIAL";
            // CRITICAL FIX: Cap cumQty at quantity to prevent overbilling (Bug: order for
            // 70 qty filled 100)
            // SQL: cum_qty = LEAST(cum_qty + additionalFillQty, quantity)
            String sql = "UPDATE orders SET status=?, cum_qty=LEAST(cum_qty+?, quantity), leaves_qty=?, last_exec_time=NOW() WHERE order_id=?";

            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, status);
                stmt.setBigDecimal(2, additionalFillQty);
                stmt.setBigDecimal(3, leavesQty);
                stmt.setString(4, orderId);

                int rows = stmt.executeUpdate();
                if (rows > 0) {
                    log.debug("Updated order {} status to {} with +{} fill (capped at qty), leaves={}",
                            orderId, status, additionalFillQty, leavesQty);
                } else {
                    log.warn("Order {} not found for status update", orderId);
                }
            }
        } catch (SQLException e) {
            log.error("Error updating order status for order {}", orderId, e);
        }
    }

    /**
     * Graceful shutdown trigger (called on application shutdown).
     */
    public void shutdown() {
        running = false;
        log.info("AsyncExecutionPersister shutdown initiated");
    }
}
