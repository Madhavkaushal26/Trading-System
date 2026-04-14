package com.trading.matching.repository;

import com.trading.matching.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for accessing Order entities from the database.
 */
@Repository
public interface OrderRepository extends JpaRepository<Order, String> {

    /**
     * Find all orders with a specific status.
     * 
     * @param status the order status (e.g., "NEW", "PARTIAL", "FILLED")
     * @return list of orders with that status
     */
    List<Order> findByStatus(String status);

    /**
     * Find all orders for a specific symbol with a given status.
     * 
     * @param symbol the trading symbol (e.g., "GOOG")
     * @param status the order status
     * @return list of matching orders
     */
    List<Order> findBySymbolAndStatus(String symbol, String status);
}
