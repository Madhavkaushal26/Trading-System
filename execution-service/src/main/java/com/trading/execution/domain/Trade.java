package com.trading.execution.domain;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * JPA Entity representing a trade record in the trades table.
 * Used for live blotter display showing matched trades between buy and sell
 * orders.
 */
@Entity
@Table(name = "trades")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Trade {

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

    @Column(name = "buy_leaves_qty")
    private BigDecimal buyLeavesQty;

    @Column(name = "sell_leaves_qty")
    private BigDecimal sellLeavesQty;

    @Column(name = "matched_at", columnDefinition = "TIMESTAMP DEFAULT CURRENT_TIMESTAMP")
    private Instant matchedAt;
}
