package com.trading.order.cache;

import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory cache of valid trading symbols.
 * Loaded from security_master table at startup.
 */
@Slf4j
@Component
public class SecurityMasterCache {

    private final JdbcTemplate jdbcTemplate;
    private final ConcurrentHashMap<String, Boolean> symbols = new ConcurrentHashMap<>();

    public SecurityMasterCache(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Load all valid symbols from security_master table.
     * Called automatically after bean construction.
     */
    @jakarta.annotation.PostConstruct
    public void loadSymbols() {
        try {
            symbols.clear();
            String sql = "SELECT symbol FROM security_master";
            jdbcTemplate.query(sql, rs -> {
                String symbol = rs.getString("symbol");
                symbols.put(symbol, true);
                log.debug("Cached symbol: {}", symbol);
            });
            log.info("Loaded {} symbols into cache", symbols.size());
        } catch (Exception e) {
            log.error("Failed to load symbols from security_master", e);
        }
    }

    /**
     * Check if a symbol is valid and tradeable.
     *
     * @param symbol the trading symbol
     * @return true if symbol exists in security_master
     */
    public boolean isValidSymbol(String symbol) {
        return symbols.containsKey(symbol);
    }

    /**
     * Get the count of cached symbols.
     *
     * @return number of symbols
     */
    public int getSymbolCount() {
        return symbols.size();
    }
}
