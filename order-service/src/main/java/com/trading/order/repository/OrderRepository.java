package com.trading.order.repository;

import com.trading.order.domain.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * JPA repository for Order entity.
 * Provides database access for orders.
 */
@Repository
public interface OrderRepository extends JpaRepository<Order, String> {

    /**
     * Find an order by client order ID.
     *
     * @param clOrdId the client order ID
     * @return Optional containing the Order if found
     */
    Optional<Order> findByClOrdId(String clOrdId);

    /**
     * Find an order by order ID.
     *
     * @param orderId the server-generated order ID
     * @return Optional containing the Order if found
     */
    Optional<Order> findByOrderId(String orderId);
}
