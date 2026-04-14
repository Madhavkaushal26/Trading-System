package com.trading.pricing.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration properties for Black-Scholes pricing parameters.
 * Binds pricing.* properties from application.properties.
 */
@Component
@ConfigurationProperties(prefix = "pricing")
@Data
public class PricingConfig {

    /**
     * Risk-free interest rate (annual, as a decimal).
     * Example: 0.05 for 5%
     */
    private double riskFreeRate;

    /**
     * Volatility (annual, as a decimal).
     * Example: 0.20 for 20%
     */
    private double volatility;

    /**
     * Time to expiry for options (years).
     * Example: 1.0 for 1 year
     */
    private double timeToExpiry;
}
