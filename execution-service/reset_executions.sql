-- PostgreSQL script to reset the executions table
-- Run this as: psql -U postgres -d trading_system -f reset_executions.sql

DROP TABLE IF EXISTS executions CASCADE;

CREATE TABLE executions (
    exec_id VARCHAR(100) PRIMARY KEY,
    buy_order_id VARCHAR(100) NOT NULL,
    sell_order_id VARCHAR(100) NOT NULL,
    symbol VARCHAR(20) NOT NULL,
    exec_qty NUMERIC(18,2) NOT NULL,
    exec_price NUMERIC(18,2) NOT NULL,
    matched_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Create indexes for query performance
CREATE INDEX idx_executions_symbol ON executions(symbol);
CREATE INDEX idx_executions_buy_order ON executions(buy_order_id);
CREATE INDEX idx_executions_sell_order ON executions(sell_order_id);
CREATE INDEX idx_executions_matched_at ON executions(matched_at DESC);

-- Verify table created
SELECT 'Executions table created successfully' as message;
\d executions
