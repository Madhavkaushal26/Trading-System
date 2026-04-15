package com.trading.execution.repository;

import com.trading.execution.domain.Trade;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repository for Trade entities (live blotter display).
 */
@Repository
public interface TradeRepository extends JpaRepository<Trade, String> {
}
