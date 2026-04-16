-- Create orders table
CREATE TABLE orders (
    order_id VARCHAR PRIMARY KEY,
    cl_ord_id VARCHAR,
    symbol VARCHAR(20),
    side CHAR(1),
    price NUMERIC(15,2),
    quantity NUMERIC(15,0),
    cum_qty NUMERIC(15,0) DEFAULT 0,
    leaves_qty NUMERIC(15,0),
    avg_px NUMERIC(15,2),
    status VARCHAR(20),
    timestamp TIMESTAMPTZ DEFAULT now(),
    exec_type CHAR(1),
    last_exec_id VARCHAR(100),
    last_exec_time TIMESTAMPTZ,
    created_at TIMESTAMPTZ DEFAULT now()
);

-- Create executions table (audit record of both sides of a fill)
CREATE TABLE executions (
    exec_id VARCHAR PRIMARY KEY,
    buy_order_id VARCHAR,
    sell_order_id VARCHAR,
    symbol VARCHAR(20),
    exec_qty NUMERIC,
    exec_price NUMERIC(15,2),
    matched_at TIMESTAMPTZ DEFAULT now()
);

-- Create trades table (for live blotter display - MATCH records)
CREATE TABLE trades (
    exec_id VARCHAR PRIMARY KEY,
    buy_order_id VARCHAR,
    sell_order_id VARCHAR,
    symbol VARCHAR(20),
    exec_qty NUMERIC,
    exec_price NUMERIC(15,2),
    buy_leaves_qty NUMERIC(15,0),
    sell_leaves_qty NUMERIC(15,0),
    matched_at TIMESTAMPTZ DEFAULT now()
);

-- Create security_master table
CREATE TABLE security_master (
    symbol VARCHAR(20) PRIMARY KEY,
    description VARCHAR(100),
    lot_size INT DEFAULT 1
);

-- Create customer_master table
CREATE TABLE customer_master (
    customer_code VARCHAR(20) PRIMARY KEY,
    customer_name VARCHAR(100),
    customer_type VARCHAR(20),
    credit_limit NUMERIC(20,2)
);

-- Seed security_master with 13 symbols
INSERT INTO security_master (symbol, description, lot_size) VALUES
    ('GOOG', 'Alphabet Inc.', 1),
    ('MSFT', 'Microsoft Corporation', 1),
    ('IBM', 'International Business Machines Corp', 1),
    ('AAPL', 'Apple Inc.', 1),
    ('AMZN', 'Amazon.com Inc.', 1),
    ('TSLA', 'Tesla', 1),
    ('SPY', 'S&P 500 ETF', 1),
    ('QQQ', 'Nasdaq ETF', 1),
    ('ORCL', 'Oracle', 1),
    ('CSCO', 'Cisco', 1),
    ('DIS', 'Disney', 1),
    ('MA', 'Mastercard', 1),
    ('BAC', 'Bank of America', 1)
    ON CONFLICT DO NOTHING;

-- Seed customer_master with two clients
INSERT INTO customer_master (customer_code, customer_name, customer_type, credit_limit) VALUES
    ('CLIENT_A', 'Retail Investment LLC', 'RETAIL', 500000.00),
    ('CLIENT_B', 'Institutional Capital Partners', 'INSTITUTIONAL', 50000000.00)
    ON CONFLICT DO NOTHING;

-- Create indexes for performance
CREATE INDEX IF NOT EXISTS idx_orders_symbol ON orders(symbol);
CREATE INDEX IF NOT EXISTS idx_orders_status ON orders(status);
CREATE INDEX IF NOT EXISTS idx_orders_created ON orders(created_at);
CREATE INDEX IF NOT EXISTS idx_orders_cl_ord ON orders(cl_ord_id);
CREATE INDEX IF NOT EXISTS idx_exec_buy ON executions(buy_order_id);
CREATE INDEX IF NOT EXISTS idx_exec_sell ON executions(sell_order_id);
CREATE INDEX IF NOT EXISTS idx_exec_symbol ON executions(symbol);
CREATE INDEX IF NOT EXISTS idx_exec_matched ON executions(matched_at);
CREATE INDEX IF NOT EXISTS idx_trades_symbol ON trades(symbol);
CREATE INDEX IF NOT EXISTS idx_trades_matched ON trades(matched_at);
