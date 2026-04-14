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
    ord_status VARCHAR(20),
    created_at TIMESTAMPTZ DEFAULT now()
);

-- Create executions table
CREATE TABLE executions (
    exec_id VARCHAR PRIMARY KEY,
    order_id VARCHAR REFERENCES orders(order_id),
    symbol VARCHAR(20),
    side CHAR(1),
    exec_qty NUMERIC,
    exec_price NUMERIC(15,2),
    cum_qty NUMERIC(15,0),
    leaves_qty NUMERIC(15,0),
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

-- Seed security_master with 5 symbols
INSERT INTO security_master (symbol, description, lot_size) VALUES
    ('GOOG', 'Alphabet Inc.', 1),
    ('MSFT', 'Microsoft Corporation', 1),
    ('IBM', 'International Business Machines Corp', 1),
    ('AAPL', 'Apple Inc.', 1),
    ('AMZN', 'Amazon.com Inc.', 1);

-- Seed customer_master with two clients
INSERT INTO customer_master (customer_code, customer_name, customer_type, credit_limit) VALUES
    ('CLIENT_A', 'Retail Investment LLC', 'RETAIL', 500000.00),
    ('CLIENT_B', 'Institutional Capital Partners', 'INSTITUTIONAL', 50000000.00);
