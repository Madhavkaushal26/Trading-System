package com.trading.matching.service;

import com.trading.matching.domain.BookOrder;
import com.trading.matching.entity.Order;
import com.trading.matching.registry.OrderBookRegistry;
import com.trading.matching.repository.OrderRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Service to bootstrap the matching engine with historical orders from the
 * database.
 * On application startup, loads all NEW orders and adds them to the in-memory
 * order book.
 * This ensures the matching engine can match new orders against existing
 * unmatched orders.
 */
@Slf4j
@Service
public class OrderBootstrapService {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderBookRegistry orderBookRegistry;

    /**
     * Load all NEW orders from database on application startup.
     * This rebuilds the in-memory order book state.
     */
    @PostConstruct
    public void bootstrapOrdersFromDatabase() {
        try {
            log.info("=== BOOTSTRAPPING MATCHING ENGINE FROM DATABASE ===");

            // Load all orders with NEW status
            List<Order> newOrders = orderRepository.findByStatus("NEW");

            if (newOrders.isEmpty()) {
                log.info("No NEW orders found in database. Starting with empty order book.");
                return;
            }

            log.info("Found {} NEW orders in database. Loading into order book...", newOrders.size());

            // Add each order to the order book
            int successCount = 0;
            int failureCount = 0;

            for (Order order : newOrders) {
                try {
                    // Validate essential fields
                    if (order.getOrderId() == null || order.getOrderId().isEmpty()) {
                        log.warn("Skipping order: missing orderId");
                        failureCount++;
                        continue;
                    }
                    if (order.getSymbol() == null || order.getSymbol().isEmpty()) {
                        log.warn("Skipping order {}: missing symbol", order.getOrderId());
                        failureCount++;
                        continue;
                    }
                    if (order.getSide() == null) {
                        log.warn("Skipping order {}: missing side", order.getOrderId());
                        failureCount++;
                        continue;
                    }
                    if (order.getQuantity() == null || order.getQuantity().signum() <= 0) {
                        log.warn("Skipping order {}: invalid quantity={}", order.getOrderId(), order.getQuantity());
                        failureCount++;
                        continue;
                    }
                    if (order.getPrice() == null || order.getPrice().signum() < 0) {
                        log.warn("Skipping order {}: invalid price={}", order.getOrderId(), order.getPrice());
                        failureCount++;
                        continue;
                    }

                    // Calculate remaining quantity intelligently
                    BigDecimal remainingQty = order.getLeavesQty();
                    if (remainingQty == null || remainingQty.signum() < 0) {
                        // If leavesQty is null/invalid, recalculate it
                        BigDecimal cumQty = order.getCumQty() != null ? order.getCumQty() : java.math.BigDecimal.ZERO;
                        remainingQty = order.getQuantity().subtract(cumQty);
                        log.debug("Recalculated remainingQty for {}: {} - {} = {}",
                                order.getOrderId(), order.getQuantity(), cumQty, remainingQty);
                    }

                    // Convert database Order to BookOrder
                    BookOrder bookOrder = BookOrder.builder()
                            .orderId(order.getOrderId())
                            .clOrdId(order.getClOrdId() != null ? order.getClOrdId() : order.getOrderId())
                            .symbol(order.getSymbol())
                            .side(order.getSide())
                            .ordType('2') // Assume limit orders
                            .price(order.getPrice())
                            .remainingQty(remainingQty)
                            .originalQty(order.getQuantity())
                            .arrivedAt(order.getTimestamp() != null ? order.getTimestamp() : Instant.now())
                            .build();

                    // Add to order book
                    var orderBook = orderBookRegistry.getOrCreate(order.getSymbol());

                    if (order.getSide() == '1') {
                        // Buy side
                        orderBook.addBidOrder(bookOrder);
                        log.info("✅ Loaded BUY order: {} {} @ {} (leaves={})",
                                order.getOrderId(), order.getQuantity(), order.getPrice(), remainingQty);
                    } else {
                        // Sell side
                        orderBook.addAskOrder(bookOrder);
                        log.info("✅ Loaded SELL order: {} {} @ {} (leaves={})",
                                order.getOrderId(), order.getQuantity(), order.getPrice(), remainingQty);
                    }

                    successCount++;

                } catch (NullPointerException npe) {
                    log.error("❌ NPE loading order {}: missing field", order != null ? order.getOrderId() : "null",
                            npe);
                    failureCount++;
                } catch (Exception e) {
                    log.error("❌ Error loading order {}: {}", order != null ? order.getOrderId() : "null",
                            e.getMessage(), e);
                    failureCount++;
                }
            }

            log.info("=== BOOTSTRAP COMPLETE: {} succeeded, {} failed ===", successCount, failureCount);

        } catch (Exception e) {
            log.error("Critical error during order bootstrap", e);
            // Don't fail startup, just log and continue with empty order book
        }
    }
}
