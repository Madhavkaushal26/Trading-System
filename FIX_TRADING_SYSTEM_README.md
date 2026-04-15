# FIX Trading System - Database & Execution Service Fix

## Problems Identified

1. **FIX Order Side Issue**: You sent SELL orders (54=2) but execution service was marking ALL trades as BUY (side='B')
2. **UI Duplicate Orders**: Showed 2 BUY orders instead of 1 BUY + 1 SELL
3. **Database Constraint Error**: `null value in column "order_id"` - Database schema didn't match entity

## Root Cause Analysis

The Execution entity was:

- ❌ Storing only a single `orderId` field (not buy/sell distinction)
- ❌ Hardcoding `side='B'` for ALL trades (losing sell-side info)
- ❌ Not providing `orderId` when persisting (null violation)

## Changes Made

### 1. Execution Entity ([Execution.java](execution-service/src/main/java/com/trading/execution/domain/Execution.java))

```diff
BEFORE:
- char side (hardcoded to 'B')
- String orderId (single order)

AFTER:
+ String buyOrderId (buy side order)
+ String sellOrderId (sell side order)
- Removed side field (both orders in one record)
```

### 2. TradeEventConsumer ([TradeEventConsumer.java](execution-service/src/main/java/com/trading/execution/consumer/TradeEventConsumer.java))

```diff
BEFORE:
execution = Execution.builder()
  .side('B')  // ❌ HARDCODED
  .build()  // ❌ No orderId provided

AFTER:
execution = Execution.builder()
  .buyOrderId(trade.getBuyOrderId())   // ✅ Actual buy order
  .sellOrderId(trade.getSellOrderId()) // ✅ Actual sell order
  .build()
```

### 3. Database Schema Migration

- Created new migration: [V2\_\_Fix_Execution_Schema.sql](src/main/resources/db/migration/V2__Fix_Execution_Schema.sql)
- Columns: exec_id, buy_order_id, sell_order_id, symbol, exec_qty, exec_price, matched_at, created_at
- Both order IDs are NOT NULL (required for audit trail)

## Steps to Fix

### Step 1: Rebuild Execution Service

```powershell
cd "c:\Users\madha\Downloads\CMT Lab\FInal\execution-service"
mvn clean package -DskipTests -q
```

### Step 2: Reset Database

```powershell
# Option A: Using psql directly
cd "c:\Users\madha\Downloads\CMT Lab\FInal\execution-service"
psql -U postgres -d trading_system -f reset_executions.sql

# Option B: Manual SQL (run in pgAdmin or psql)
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
```

### Step 3: Start Services

```powershell
# Kill any running Java processes
taskkill /IM java.exe /F 2>$null

# Start execution service
cd "c:\Users\madha\Downloads\CMT Lab\FInal\execution-service"
java -jar target/execution-service-1.0.0.jar

# In another terminal, start ws-gateway-service
cd "c:\Users\madha\Downloads\CMT Lab\FInal\ws-gateway-service"
mvn clean package -DskipTests -q
java -jar target/ws-gateway-service-1.0.0.jar
```

### Step 4: Rebuild and Restart UI

```powershell
cd "c:\Users\madha\Downloads\CMT Lab\FInal\UI\trading-ui"
ng serve --port 4201
```

## Expected Behavior After Fix

✅ **FIX Protocol**:

- SELL orders (54=2) → Recorded as sell execution
- BUY orders (54=1) → Recorded as buy execution

✅ **UI - Orders Screen**:

- Shows ALL orders with proper side (BUY/SELL)
- Status: NEW, PARTIAL, FILLED, CANCELLED
- Shows fill percentage

✅ **UI - Live Blotter**:

- Shows only pending/unmatched orders
- No duplicate orders
- Clean display without malformed rows

✅ **Database**:

- Executions table stores both buy and sell order IDs
- No null constraint violations
- Proper audit trail of all trades

## Testing

Send a test order sequence:

```
1. Send SELL order: 100 shares @ 60.00
2. Send BUY order: 100 shares @ 60.00
3. Verify execution happens
```

Expected in **Orders screen**:

- 1 SELL order (FILLED status)
- 1 BUY order (FILLED status)

NOT:

- 2 BUY orders ❌

## Files Changed

- `execution-service/src/main/java/com/trading/execution/domain/Execution.java` - Entity schema
- `execution-service/src/main/java/com/trading/execution/consumer/TradeEventConsumer.java` - Consumer logic
- `execution-service/src/main/resources/db/migration/V2__Fix_Execution_Schema.sql` - DB migration
- `execution-service/reset_executions.sql` - Manual reset script
