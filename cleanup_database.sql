-- Database Cleanup Script
-- Truncates all trading data tables to start fresh
-- WARNING: This will DELETE ALL DATA - use carefully!

-- Disable foreign key checks temporarily (if needed)
-- PostgreSQL doesn't need this, but keeping for reference

-- Delete all data from tables in dependency order
DELETE FROM trades;
DELETE FROM executions;
DELETE FROM orders;

-- Reset sequences (if any auto-increment columns)
-- PostgreSQL: Reset sequences if used
ALTER SEQUENCE IF EXISTS orders_id_seq RESTART WITH 1;
ALTER SEQUENCE IF EXISTS executions_id_seq RESTART WITH 1;
ALTER SEQUENCE IF EXISTS trades_id_seq RESTART WITH 1;

-- Verify tables are empty
SELECT 'orders' AS table_name, COUNT(*) AS row_count FROM orders
UNION ALL
SELECT 'executions', COUNT(*) FROM executions
UNION ALL
SELECT 'trades', COUNT(*) FROM trades;

COMMIT;
