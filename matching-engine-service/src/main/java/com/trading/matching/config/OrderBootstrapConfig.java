package com.trading.matching.config;

import com.trading.matching.domain.BookOrder;
import com.trading.matching.entity.Order;
import com.trading.matching.registry.OrderBookRegistry;
import com.trading.matching.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;
import java.util.List;

/**
 * Configuration for bootstrapping order book from database at application
 * startup.
 * Uses ApplicationRunner to ensure all Spring beans are fully initialized.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class OrderBootstrapConfig {

    private final OrderRepository orderRepository;
    private final OrderBookRegistry orderBookRegistry;

    /**
     * Bootstrap orders from database when application is ready.
     */
    @Bean
    public ApplicationRunner bootstrapOrdersRunner() {
        return args -> {
            try {
                log.info("=== STARTING ORDER BOOK BOOTSTRAP FROM DATABASE ===");

                // Load all NEW orders
                List<Order> newOrders = orderRepository.findByStatus("NEW");

                if (newOrders.isEmpty()) {
                    log.info("No NEW orders found in database. Order book will start empty.");
                    log.info("=== BOOTSTRAP COMPLETE: 0 orders loaded ===");
                    return;
                }

                log.info("Found {} NEW orders. Loading into order book...", newOrders.size());

                // Add each order to the order book
                int loadedCount = 0;
                for (Order order : newOrders) {
                    try {
                        BookOrder bookOrder = BookOrder.builder()
                                .orderId(order.getOrderId())
                                .clOrdId(order.getClOrdId())
                                .symbol(order.getSymbol())
                                .side(order.getSide())
                                .ordType('2') // Assume limit orders
                                .price(order.getPrice())
                                .remainingQty(order.getLeavesQty() != null ? order.getLeavesQty() : order.getQuantity())
                                .originalQty(order.getQuantity())
                                .arrivedAt(order.getTimestamp() != null ? order.getTimestamp() : Instant.now())
                                .build();

                        var orderBook = orderBookRegistry.getOrCreate(order.getSymbol());

                        // Add to order book
                        if (order.getSide() == '1') {
                            orderBook.addBidOrder(bookOrder);
                            log.debug("Loaded BUY order: {} {} @ {} (leaves={})",
                                    order.getOrderId(), order.getQuantity(), order.getPrice(), order.getLeavesQty());
                        } else {
                            orderBook.addAskOrder(bookOrder);
                            log.debug("Loaded SELL order: {} {} @ {} (leaves={})",
                                    order.getOrderId(), order.getQuantity(), order.getPrice(), order.getLeavesQty());
                        }

                        loadedCount++;
                    } catch (Exception e) {
                        log.error("Error loading order {} into order book", order.getOrderId(), e);
                    }
                }

                log.info("=== BOOTSTRAP COMPLETE: {} orders loaded into order book ===", loadedCount);

            } catch (Exception e) {
                log.error("CRITICAL ERROR during order bootstrap!", e);
                log.error("Matching engine will operate with empty order book");
            }
        };
    }
}
