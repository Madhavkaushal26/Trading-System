package com.trading.execution.consumer;

import com.trading.events.ExecutionReportEvent;
import com.trading.events.KafkaTopics;
import com.trading.events.TradeEvent;
import com.trading.execution.domain.Execution;
import com.trading.execution.domain.Trade;
import com.trading.execution.repository.TradeRepository;
import com.trading.execution.service.AsyncExecutionPersister;
import com.trading.execution.service.ExecReportBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Kafka listener for incoming TradeEvents from the Matching Engine.
 * Processes each trade by:
 * 1. Building two ExecutionReportEvents (buy and sell sides)
 * 2. Publishing execution reports to Kafka
 * 3. Updating order status in the orders table
 * 4. Queuing execution record for async persistence
 */
@Slf4j
@Component
public class TradeEventConsumer {

    @Autowired
    private ExecReportBuilder execReportBuilder;

    @Autowired
    private AsyncExecutionPersister persister;

    @Autowired
    private TradeRepository tradeRepository;

    @Autowired
    private KafkaTemplate<String, ExecutionReportEvent> kafkaTemplate;

    /**
     * Consume trade events and process both buy and sell execution reports.
     * Saves execution record for audit trail (both sides of the trade).
     * Saves trade record for live blotter display.
     */
    @KafkaListener(topics = KafkaTopics.TRADES_EXECUTED, groupId = "execution-service-group")
    public void processTrade(TradeEvent trade) {
        try {
            log.debug("Received TradeEvent: {} for {}", trade.getExecId(), trade.getSymbol());

            // Process buy side
            ExecutionReportEvent buyReport = execReportBuilder.buildForSide(trade, "buy");
            kafkaTemplate.send(KafkaTopics.EXECUTIONS_ACK, buyReport.getClOrdId(), buyReport);

            persister.updateOrderStatus(trade.getBuyOrderId(),
                    trade.getExecQty(),
                    trade.getBuyLeavesQty());

            // Process sell side
            ExecutionReportEvent sellReport = execReportBuilder.buildForSide(trade, "sell");
            kafkaTemplate.send(KafkaTopics.EXECUTIONS_ACK, sellReport.getClOrdId(), sellReport);

            persister.updateOrderStatus(trade.getSellOrderId(),
                    trade.getExecQty(),
                    trade.getSellLeavesQty());

            // Persist execution record (audit record with both buy and sell order IDs)
            Execution execution = Execution.builder()
                    .execId(trade.getExecId())
                    .buyOrderId(trade.getBuyOrderId())
                    .sellOrderId(trade.getSellOrderId())
                    .symbol(trade.getSymbol())
                    .execQty(trade.getExecQty())
                    .execPrice(trade.getExecPrice())
                    .matchedAt(Instant.now())
                    .build();

            persister.enqueue(execution);

            // Persist trade record for live blotter display (no FK constraints)
            Trade tradeRecord = Trade.builder()
                    .execId(trade.getExecId())
                    .buyOrderId(trade.getBuyOrderId())
                    .sellOrderId(trade.getSellOrderId())
                    .symbol(trade.getSymbol())
                    .execQty(trade.getExecQty())
                    .execPrice(trade.getExecPrice())
                    .buyLeavesQty(trade.getBuyLeavesQty())
                    .sellLeavesQty(trade.getSellLeavesQty())
                    .matchedAt(Instant.now())
                    .build();

            tradeRepository.save(tradeRecord);

            log.info("FILL {} shares of {} @ {} | buy:{} sell:{}",
                    trade.getExecQty(), trade.getSymbol(), trade.getExecPrice(),
                    trade.getBuyOrderId(), trade.getSellOrderId());

        } catch (Exception e) {
            log.error("Error processing trade event {}", trade.getExecId(), e);
        }
    }
}
