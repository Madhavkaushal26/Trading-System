package com.trading.matching.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * JPA entity for Order table.
 * Used by matching engine to load historical orders from database on startup.
 */
@Entity
@Table(name = "orders")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Order {

    @Id
    @Column(name = "order_id")
    private String orderId;

    @Column(name = "cl_ord_id")
    private String clOrdId;

    @Column(name = "symbol", length = 20)
    private String symbol;

    @Column(name = "side", length = 1)
    private Character side;

    @Column(name = "price", precision = 15, scale = 2)
    private BigDecimal price;

    @Column(name = "quantity", precision = 15, scale = 0)
    private BigDecimal quantity;

    @Column(name = "cum_qty", precision = 15, scale = 0)
    private BigDecimal cumQty;

    @Column(name = "leaves_qty", precision = 15, scale = 0)
    private BigDecimal leavesQty;

    @Column(name = "status", length = 20)
    private String status;

    @Column(name = "timestamp")
    private Instant timestamp;
}
