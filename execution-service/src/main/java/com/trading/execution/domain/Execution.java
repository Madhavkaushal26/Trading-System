package com.trading.execution.domain;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * JPA Entity representing an execution record in the executions table.
 * Stores the matched trade with both buy and sell order IDs.
 * This entity is primarily used for audit trail and reconciliation purposes.
 */
@Entity
@Table(name = "executions")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Execution {

    @Id
    @Column(name = "exec_id")
    private String execId;

    @Column(name = "buy_order_id", nullable = false)
    private String buyOrderId;

    @Column(name = "sell_order_id", nullable = false)
    private String sellOrderId;

    @Column(name = "symbol", length = 20, nullable = false)
    private String symbol;

    @Column(name = "exec_qty", nullable = false)
    private BigDecimal execQty;

    @Column(name = "exec_price", nullable = false)
    private BigDecimal execPrice;

    @Column(name = "matched_at", columnDefinition = "TIMESTAMP DEFAULT CURRENT_TIMESTAMP")
    private Instant matchedAt;

    @Column(name = "created_at", columnDefinition = "TIMESTAMP DEFAULT CURRENT_TIMESTAMP")
    private Instant createdAt;
}
