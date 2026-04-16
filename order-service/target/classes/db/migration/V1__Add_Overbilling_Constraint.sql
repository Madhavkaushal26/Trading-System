-- V1__Add_Overbilling_Constraint.sql
-- Prevent orders from being filled more than their original quantity
-- Bug fix: Ensure cum_qty never exceeds quantity (e.g., 70 qty order should not be filled for 100)

-- Add CHECK constraint to orders table
-- This constraint ensures cumulative filled quantity never exceeds original order quantity
ALTER TABLE orders
ADD CONSTRAINT chk_cumqty_not_exceeds_qty
CHECK (cum_qty <= quantity);

-- Create index on cum_qty for monitoring/reporting
CREATE INDEX idx_orders_cum_qty ON orders(cum_qty);

-- Log the constraint addition
-- SELECT 'Overbilling prevention constraint added to orders table' AS migration_note;
