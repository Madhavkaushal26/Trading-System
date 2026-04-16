package com.trading.execution.controller;

import com.trading.execution.domain.Trade;
import com.trading.execution.repository.TradeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * REST Controller for Trade endpoints.
 * Provides endpoints for fetching traded records from the database.
 */
@Slf4j
@RestController
@RequestMapping("/api/trades")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class TradeController {

    private final TradeRepository tradeRepository;

    /**
     * Fetch all trades for today
     * 
     * @return List of trades executed today, sorted by matchedAt descending
     */
    @GetMapping("/today")
    public List<Trade> getTradesToday() {
        LocalDate today = LocalDate.now(ZoneId.of("UTC"));
        Instant startOfDay = today.atStartOfDay(ZoneId.of("UTC")).toInstant();
        Instant endOfDay = today.plusDays(1).atStartOfDay(ZoneId.of("UTC")).toInstant();

        List<Trade> trades = tradeRepository.findByMatchedAtBetween(startOfDay, endOfDay,
                Sort.by(Sort.Direction.DESC, "matchedAt"));

        log.info("Fetched {} trades for today", trades.size());
        return trades;
    }

    /**
     * Fetch recent trades
     * 
     * @param limit maximum number of trades to return (default: 100, max: 500)
     * @return List of recent trades sorted by matchedAt descending
     */
    @GetMapping("/recent")
    public List<Trade> getRecentTrades(@RequestParam(defaultValue = "100") int limit) {
        int maxLimit = Math.min(Math.max(limit, 1), 500);
        return tradeRepository.findAll(
                Sort.by(Sort.Direction.DESC, "matchedAt")).stream()
                .limit(maxLimit)
                .toList();
    }

    /**
     * Fetch trades by symbol
     * 
     * @param symbol trading symbol
     * @return List of trades for the symbol
     */
    @GetMapping("/symbol/{symbol}")
    public List<Trade> getTradesBySymbol(@PathVariable String symbol) {
        return tradeRepository.findBySymbol(symbol, Sort.by(Sort.Direction.DESC, "matchedAt"));
    }

    /**
     * Health check endpoint
     */
    @GetMapping("/health")
    public String health() {
        return "Trade API is healthy";
    }
}
