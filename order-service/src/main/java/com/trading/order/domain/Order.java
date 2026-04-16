package com.trading.order.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Order entity representing a traded order.
 * Mapped to the "orders" table in PostgreSQL.
 */
@Entity
@Table(name = "orders")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.ALWAYS)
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

    @Column(name = "quantity", precision = 15, scale = 2)
    private BigDecimal quantity;

    @Column(name = "cum_qty", precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal cumQty = BigDecimal.ZERO;

    @Column(name = "leaves_qty", precision = 15, scale = 2)
    private BigDecimal leavesQty;

    @Column(name = "avg_px", precision = 15, scale = 2)
    private BigDecimal avgPx;

    @Column(name = "status", length = 20)
    private String status;

    @Column(name = "timestamp")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", timezone = "UTC")
    private Instant timestamp;

    @Column(name = "exec_type", length = 1)
    private Character execType;

    @Column(name = "last_exec_id", length = 100)
    private String lastExecId;

    @Column(name = "last_exec_time")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", timezone = "UTC")
    private Instant lastExecTime;

    public BigDecimal getFilledQty() {
        return cumQty != null ? cumQty : BigDecimal.ZERO;
    }

    public BigDecimal getLeavesQty() {
        return leavesQty != null ? leavesQty : (quantity != null ? quantity : BigDecimal.ZERO);
    }
}
