package com.trading.matching.service;

import com.trading.matching.domain.BookOrder;
import com.trading.matching.entity.Order;
import com.trading.matching.registry.OrderBookRegistry;
import com.trading.matching.repository.OrderRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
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
            for (Order order : newOrders) {
                try {
                    // Convert database Order to BookOrder
                    BookOrder bookOrder = BookOrder.builder()
                            .orderId(order.getOrderId())
                            .clOrdId(order.getClOrdId())
                            .symbol(order.getSymbol())
                            .side(order.getSide())
                            .ordType('2') // Assume limit orders (not all orders were necessarily limit)
                            .price(order.getPrice())
                            .remainingQty(order.getLeavesQty() != null ? order.getLeavesQty() : order.getQuantity())
                            .originalQty(order.getQuantity())
                            .arrivedAt(order.getTimestamp() != null ? order.getTimestamp() : Instant.now())
                            .build();

                    // Add to order book (but don't try to match)
                    var orderBook = orderBookRegistry.getOrCreate(order.getSymbol());

                    // Add directly to book without matching (these are historical orders that
                    // already exist)
                    if (order.getSide() == '1') {
                        // Buy side - sorted HIGH to LOW
                        orderBook.addBidOrder(bookOrder);
                    } else {
                        // Sell side - sorted LOW to HIGH
                        orderBook.addAskOrder(bookOrder);
                    }

                    log.debug("Loaded order: {} {} {} @ {} (leaves={})",
                            order.getOrderId(), order.getSide() == '1' ? "BUY" : "SELL",
                            order.getQuantity(), order.getPrice(), order.getLeavesQty());

                } catch (Exception e) {
                    log.error("Error loading order {} into order book", order.getOrderId(), e);
                }
            }

            log.info("=== BOOTSTRAP COMPLETE: {} orders loaded into order book ===", newOrders.size());

        } catch (Exception e) {
            log.error("Critical error during order bootstrap", e);
            // Don't fail startup, just log and continue with empty order book
        }
    }
}
