package com.trading.order.controller;

import com.trading.order.domain.Order;
import com.trading.order.repository.OrderRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;

/**
 * REST controller for Order queries.
 * Provides endpoints for fetching orders to UI dashboard.
 */
@Slf4j
@RestController
@RequestMapping("/api/orders")
@CrossOrigin(origins = "http://localhost:4200")
public class OrderController {

    private final OrderRepository orderRepository;

    public OrderController(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    /**
     * Get recent orders with optional limit.
     * Returns orders sorted by timestamp descending (most recent first).
     * 
     * @param limit maximum number of orders to return (default 100, max 500)
     * @return List of recent orders
     */
    @GetMapping
    public ResponseEntity<List<Order>> getRecentOrders(
            @RequestParam(value = "limit", defaultValue = "100") int limit) {
        // Cap limit to prevent excessive data transfer
        int actualLimit = Math.min(limit, 500);
        Pageable pageable = PageRequest.of(0, actualLimit,
                Sort.by(Sort.Direction.DESC, "timestamp"));

        List<Order> orders = orderRepository.findAll(pageable).getContent();
        log.info("Returning {} recent orders", orders.size());

        // Log sample order to see all fields
        if (!orders.isEmpty()) {
            Order sample = orders.get(0);
            log.info("Sample order: id={}, status={}, cumQty={}, lastExecTime={}, lastExecId={}",
                    sample.getOrderId(), sample.getStatus(), sample.getCumQty(),
                    sample.getLastExecTime(), sample.getLastExecId());
        }

        return ResponseEntity.ok(orders);
    }

    /**
     * Get orders by symbol.
     * 
     * @param symbol ticker symbol (e.g., GOOG, AAPL)
     * @param limit  maximum number of orders to return
     * @return List of orders for the symbol
     */
    @GetMapping("/symbol/{symbol}")
    public ResponseEntity<List<Order>> getOrdersBySymbol(
            @PathVariable String symbol,
            @RequestParam(value = "limit", defaultValue = "50") int limit) {
        int actualLimit = Math.min(limit, 500);
        // Note: This would need a custom query method in OrderRepository
        // For now, we'll fetch all and filter (inefficient, but works for demo)
        Pageable pageable = PageRequest.of(0, actualLimit * 2);
        List<Order> orders = orderRepository.findAll(pageable).getContent();

        List<Order> filtered = orders.stream()
                .filter(o -> symbol.equalsIgnoreCase(o.getSymbol()))
                .limit(actualLimit)
                .toList();

        log.info("Returning {} orders for symbol {}", filtered.size(), symbol);
        return ResponseEntity.ok(filtered);
    }

    /**
     * Get single order by order ID.
     * 
     * @param orderId server-generated order ID
     * @return Order if found, 404 otherwise
     */
    @GetMapping("/{orderId}")
    public ResponseEntity<Order> getOrderById(@PathVariable String orderId) {
        Optional<Order> order = orderRepository.findByOrderId(orderId);
        if (order.isPresent()) {
            log.info("Retrieved order: {}", orderId);
            return ResponseEntity.ok(order.get());
        }
        log.warn("Order not found: {}", orderId);
        return ResponseEntity.notFound().build();
    }

    /**
     * Get order by client order ID (ClOrdID).
     * 
     * @param clOrdId client-provided order ID
     * @return Order if found, 404 otherwise
     */
    @GetMapping("/by-cl-ord-id/{clOrdId}")
    public ResponseEntity<Order> getOrderByClOrdId(@PathVariable String clOrdId) {
        Optional<Order> order = orderRepository.findByClOrdId(clOrdId);
        if (order.isPresent()) {
            log.info("Retrieved order by ClOrdId: {}", clOrdId);
            return ResponseEntity.ok(order.get());
        }
        log.warn("Order not found with ClOrdId: {}", clOrdId);
        return ResponseEntity.notFound().build();
    }

    /**
     * Get orders by status.
     * 
     * @param status order status (NEW, FILLED, CANCELLED, etc)
     * @param limit  maximum number of orders to return
     * @return List of orders with given status
     */
    @GetMapping("/status/{status}")
    public ResponseEntity<List<Order>> getOrdersByStatus(
            @PathVariable String status,
            @RequestParam(value = "limit", defaultValue = "50") int limit) {
        int actualLimit = Math.min(limit, 500);
        Pageable pageable = PageRequest.of(0, actualLimit * 2);
        List<Order> orders = orderRepository.findAll(pageable).getContent();

        List<Order> filtered = orders.stream()
                .filter(o -> status.equalsIgnoreCase(o.getStatus()))
                .limit(actualLimit)
                .toList();

        log.info("Returning {} orders with status {}", filtered.size(), status);
        return ResponseEntity.ok(filtered);
    }

    /**
     * Health check endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Order Service is running");
    }
}
