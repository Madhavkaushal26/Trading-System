package com.trading.execution.repository;

import com.trading.execution.domain.Trade;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

/**
 * Repository for Trade entities (live blotter display).
 */
@Repository
public interface TradeRepository extends JpaRepository<Trade, String> {

    /**
     * Find trades within a date range
     */
    List<Trade> findByMatchedAtBetween(Instant startDate, Instant endDate, Sort sort);

    /**
     * Find trades by symbol
     */
    List<Trade> findBySymbol(String symbol, Sort sort);
}
