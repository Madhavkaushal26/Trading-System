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

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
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
            return ResponseEntity.ok(order.get());
        }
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
            return ResponseEntity.ok(order.get());
        }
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

        return ResponseEntity.ok(filtered);
    }

    /**
     * Get all orders received today (by date, UTC timezone).
     * Used for historical analysis and option pricing calculations.
     * 
     * @return List of all orders received today
     */
    @GetMapping("/today")
    public ResponseEntity<List<Order>> getTodaysOrders() {
        LocalDate today = LocalDate.now(ZoneId.of("UTC"));
        Instant startOfDay = today.atStartOfDay(ZoneId.of("UTC")).toInstant();
        Instant endOfDay = today.plusDays(1).atStartOfDay(ZoneId.of("UTC")).toInstant();

        // Fetch all orders and filter by today's date range
        List<Order> todaysOrders = orderRepository.findAll().stream()
                .filter(o -> o.getTimestamp() != null &&
                        o.getTimestamp().isAfter(startOfDay) &&
                        o.getTimestamp().isBefore(endOfDay))
                .sorted((a, b) -> a.getTimestamp().compareTo(b.getTimestamp()))
                .toList();

        return ResponseEntity.ok(todaysOrders);
    }

    /**
     * Health check endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Order Service is running");
    }
}
