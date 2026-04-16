package com.trading.order.validation;

import com.trading.events.OrderEvent;
import com.trading.events.ReplaceRequestEvent;
import com.trading.order.domain.Order;
import com.trading.order.cache.SecurityMasterCache;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * Pure validation service for order operations.
 * No Kafka or database access - only checks business rules.
 */
@Service
public class OrderValidationService {

    private final SecurityMasterCache securityMasterCache;

    public OrderValidationService(SecurityMasterCache securityMasterCache) {
        this.securityMasterCache = securityMasterCache;
    }

    /**
     * Validate a new order event.
     *
     * @param orderEvent the incoming order event
     * @return ValidationResult indicating pass/fail
     */
    public ValidationResult validateNew(OrderEvent orderEvent) {
        // Check symbol is registered
        if (!securityMasterCache.isValidSymbol(orderEvent.getSymbol())) {
            return ValidationResult.failure("Symbol not found: " + orderEvent.getSymbol());
        }

        // Check quantity is positive
        if (orderEvent.getQuantity() == null || orderEvent.getQuantity().signum() <= 0) {
            return ValidationResult.failure("Quantity must be positive");
        }

        // Check side is valid (1=Buy, 2=Sell per FIX protocol)
        if (orderEvent.getSide() == 0 || !isValidSide(orderEvent.getSide())) {
            return ValidationResult.failure("Invalid side: must be 1 (Buy) or 2 (Sell)");
        }

        // Check order type is valid (1=Market, 2=Limit)
        if (orderEvent.getOrdType() == 0 || !isValidOrdType(orderEvent.getOrdType())) {
            return ValidationResult.failure("Invalid order type: must be 1 (Market) or 2 (Limit)");
        }

        // For limit orders, price must be positive
        if (orderEvent.getOrdType() == '2' && (orderEvent.getPrice() == null || orderEvent.getPrice().signum() <= 0)) {
            return ValidationResult.failure("Limit orders must have positive price");
        }

        return ValidationResult.success();
    }

    /**
     * Validate a cancel request for an existing order.
     *
     * @param order the order to cancel
     * @return ValidationResult indicating pass/fail
     */
    public ValidationResult validateCancel(Order order) {
        // Check order exists (defensive check)
        if (order == null) {
            return ValidationResult.failure("Order not found");
        }

        // Check order is in a cancellable state
        if (!isCancellableStatus(order.getStatus())) {
            return ValidationResult.failure("Order status " + order.getStatus() + " cannot be cancelled");
        }

        // Check not already filled
        if (order.getFilledQty() != null && order.getFilledQty().compareTo(order.getQuantity()) >= 0) {
            return ValidationResult.failure("Order is fully filled and cannot be cancelled");
        }

        return ValidationResult.success();
    }

    /**
     * Validate a replace request for an existing order.
     *
     * @param order        the order to replace
     * @param replaceEvent the replace request event
     * @return ValidationResult indicating pass/fail
     */
    public ValidationResult validateReplace(Order order, ReplaceRequestEvent replaceEvent) {
        // Check order exists
        if (order == null) {
            return ValidationResult.failure("Order not found");
        }

        // Check order is in replaceable state
        if (!isReplaceableStatus(order.getStatus())) {
            return ValidationResult.failure("Order status " + order.getStatus() + " cannot be replaced");
        }

        // Check not already filled
        if (order.getFilledQty() != null && order.getFilledQty().compareTo(order.getQuantity()) >= 0) {
            return ValidationResult.failure("Order is fully filled and cannot be replaced");
        }

        // Check new quantity is positive
        if (replaceEvent.getNewQty() == null || replaceEvent.getNewQty().signum() <= 0) {
            return ValidationResult.failure("New quantity must be positive");
        }

        return ValidationResult.success();
    }

    /**
     * Check if side value is valid.
     *
     * @param side the side character
     * @return true if '1' (Buy) or '2' (Sell) - FIX protocol codes
     */
    private boolean isValidSide(char side) {
        return side == '1' || side == '2';
    }

    /**
     * Check if order type is valid.
     *
     * @param ordType the order type character
     * @return true if '1' (Market) or '2' (Limit)
     */
    private boolean isValidOrdType(char ordType) {
        return ordType == '1' || ordType == '2';
    }

    /**
     * Check if order status allows cancellation.
     *
     * @param status the order status
     * @return true if status is NEW or PARTIAL (partially filled)
     */
    private boolean isCancellableStatus(String status) {
        return status != null && (status.equals("NEW") || status.equals("PARTIAL"));
    }

    /**
     * Check if order status allows replacement.
     *
     * @param status the order status
     * @return true if status is NEW or PARTIAL (partially filled)
     */
    private boolean isReplaceableStatus(String status) {
        return status != null && (status.equals("NEW") || status.equals("PARTIAL"));
    }
}
