package com.trading.events;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Event for option pricing calculations.
 * eventType = "OPTION_PRICED"
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class OptionPriceEvent extends BaseEvent {

    /** Underlying symbol */
    private String symbol;

    /** Contract ID for the option */
    private String contractId;

    /** Current spot price of underlying */
    private BigDecimal spotPrice;

    /** Calculated call option price */
    private BigDecimal callPrice;

    /** Calculated put option price */
    private BigDecimal putPrice;

    /**
     * When the price was calculated (as String, e.g. "2026-04-14T08:02:28.123456Z")
     */
    private String calculatedAt;

    @Builder.Default
    private String eventType = "OPTION_PRICED";
}
