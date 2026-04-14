package com.trading.execution.domain;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * JPA Entity representing an execution record in the executions table.
 * Records a single side of a matched trade (the other side is tracked
 * separately).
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

    @Column(name = "order_id")
    private String orderId;

    @Column(name = "symbol", length = 20)
    private String symbol;

    @Column(name = "side", length = 1)
    private Character side;

    @Column(name = "exec_qty")
    private BigDecimal execQty;

    @Column(name = "exec_price")
    private BigDecimal execPrice;

    @Column(name = "leaves_qty")
    private BigDecimal leavesQty;

    @Column(name = "cum_qty")
    private BigDecimal cumQty;

    @Column(name = "matched_at")
    private Instant matchedAt;
}
