# TRADING PLATFORM - ARCHITECTURE & TESTING CHECKLIST

## SYSTEM ARCHITECTURE DIAGRAM

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                         TRADING PLATFORM ARCHITECTURE                       │
└─────────────────────────────────────────────────────────────────────────────┘

FRONTEND LAYER
┌──────────────────────────────────────────┐
│   Angular UI (Port 4200)                 │
│   - Trading Dashboard                    │
│   - Live Blotter                         │
│   - WebSocket STOMP Connection           │
│   - Real-time Updates                    │
└──────────────┬───────────────────────────┘
               │ WebSocket/STOMP (Port 8085)
               │
GATEWAY LAYER
┌──────────────v───────────────────────────┐
│   ws-gateway-service (Port 8085)         │
│   - STOMP Message Broker                 │
│   - Kafka Consumer (executions.ack,      │
│     options.priced, market.data)         │
│   - Broadcasts to /topic/* channels      │
└──────────────┬───────────────────────────┘
               │ Kafka Topics
               │
EVENT STREAMING LAYER (KAFKA - localhost:9092)
┌──────────────v────────────────────────────────────────────────────────────┐
│  ┌─────────────────────────────────────────────────────────────────────┐  │
│  │ Topic: orders.new          │ Topic: orders.cancel                │    │
│  │ Producer: order-service    │ Producer: OrderControl           │    │
│  │ Consumer: matching-engine  │ Consumer: matching-engine        │    │
│  └─────────────────────────────────────────────────────────────────────┘  │
│  ┌─────────────────────────────────────────────────────────────────────┐  │
│  │ Topic: trades.executed     │ Topic: executions.ack            │    │
│  │ Producer: match-engine     │ Producer: execution-service      │    │
│  │ Consumer: execution-svc    │ Consumer: ws-gateway-service     │    │
│  └─────────────────────────────────────────────────────────────────────┘  │
│  ┌─────────────────────────────────────────────────────────────────────┐  │
│  │ Topic: market.data         │ Topic: options.priced            │    │
│  │ Producer: pricing-service  │ Producer: pricing-service        │    │
│  │ Consumer: ws-gateway       │ Consumer: ws-gateway-service     │    │
│  └─────────────────────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────────────────────┘
               │
SERVICE LAYER (Spring Boot Microservices)
┌──────┬──────────┬────────────┬─────────────┬─────────────┐
│      │          │            │             │             │
v      v          v            v             v             v

FIX    ORDER     MATCHING    EXECUTION    PRICING      WS-GATEWAY
GATE   SERVICE   ENGINE      SERVICE      SERVICE      (done above)
9876   8081      8082        8083         8084
│      │         │           │            │
│      ├─────────┤           │            │
│             REST API    Kafka In   Kafka In
│                                         │
└──────┬─────────┬──────────┬────────────┘
       │         │          │
       v         v          v
┌──────────────────────────────────────────────┐
│   PostgreSQL Database (localhost:5432)       │
│   - orders table                             │
│   - executions table                         │
│   - security_master table                    │
│   - 13 trading symbols                       │
│   - Connection Pool (HikariCP)               │
└──────────────────────────────────────────────┘
```

## DATA FLOW FOR A SINGLE ORDER

```
STEP 1: ORDER SUBMISSION
  Client → REST API (order-service:8081)
  ↓
STEP 2: ORDER VALIDATION & CREATION
  order-service creates Order entity
  Saves to PostgreSQL
  Publishes to "orders.new" topic
  ↓
STEP 3: ORDER MATCHING
  matching-engine-service consumes from "orders.new"
  Matches against order book
  Publishes to "trades.executed" topic
  ↓
STEP 4: EXECUTION & PERSISTENCE
  execution-service consumes from "trades.executed"
  Creates Execution record in DB
  Updates Order status (cum_qty, leaves_qty, status)
  Publishes to "executions.ack" topic
  ↓
STEP 5: REAL-TIME UPDATE TO UI
  ws-gateway-service consumes from "executions.ack"
  Broadcasts via WebSocket to /topic/executions
  ↓
STEP 6: UI DISPLAY
  Angular UI receives WebSocket message
  Updates live blotter with execution details
  Shows status: NEW → PARTIAL → FILLED


MARKET DATA FLOW (Separate Stream)

  pricing-service (30-sec polling)
  ↓
  market-data.csv → Read quotes
  ↓
  Publish to "market.data" topic
  ↓
  ws-gateway-service consumes
  ↓
  Broadcast to /topic/market-data
  ↓
  UI updates bid/ask prices
```

## END-TO-END TESTING CHECKLIST

### PHASE 1: STARTUP VERIFICATION

- [ ] **1.1 - Services Start Without Errors**
  - [ ] fix-gateway-service starts (check for QuickFIX initialization)
  - [ ] order-service starts (check for Tomcat on 8081)
  - [ ] matching-engine-service starts
  - [ ] execution-service starts (check for DB connection)
  - [ ] pricing-service starts (check for CSV polling)
  - [ ] ws-gateway-service starts (check for STOMP broker)
  - [ ] Angular UI loads (localhost:4200)
  - [ ] **CRITICAL:** No "SerializationException" in any logs

- [ ] **1.2 - Infrastructure Connectivity**
  - [ ] All services connect to Kafka (localhost:9092)
  - [ ] execution-service connects to PostgreSQL
  - [ ] order-service connects to PostgreSQL
  - [ ] ws-gateway-service connects to Kafka
  - [ ] UI WebSocket connected to ws-gateway-service

- [ ] **1.3 - Kafka Topics Available**
  - [ ] orders.new (partition 0)
  - [ ] orders.cancel (partition 0)
  - [ ] trades.executed (partition 0)
  - [ ] executions.ack (partition 0)
  - [ ] market.data (partition 0)
  - [ ] options.priced (partition 0)
  - [ ] pricing.feedback (partition 0)

### PHASE 2: SINGLE ORDER TEST

**Command:** Submit one order via REST or FIX protocol

```bash
curl -X POST http://localhost:8081/api/orders \
  -H "Content-Type: application/json" \
  -d '{
    "symbol": "GOOG",
    "side": "BUY",
    "price": 150.00,
    "quantity": 10
  }'
```

- [ ] **2.1 - Order Created**
  - [ ] HTTP 200/201 response
  - [ ] order_id returned
  - [ ] Order visible in PostgreSQL: `SELECT * FROM orders WHERE symbol='GOOG'`
  - [ ] Status = 'NEW'

- [ ] **2.2 - Order Published to Kafka**
  - [ ] order-service log shows message published to "orders.new"
  - [ ] Message visible: `ExecReportBuilder.buildForSide` in logs

- [ ] **2.3 - Order Matching**
  - [ ] matching-engine-service consumes order
  - [ ] Log shows: "Order received from topic"
  - [ ] Trade generated (if countermatch exists)

- [ ] **2.4 - Execution Persisted**
  - [ ] execution-service receives trade
  - [ ] Log shows: "Processing execution"
  - [ ] DB: cum_qty increases, leaves_qty decreases
  - [ ] Status changes to 'PARTIAL' or 'FILLED'

- [ ] **2.5 - Execution Broadcast**
  - [ ] execution-service publishes to "executions.ack"
  - [ ] ws-gateway-service receives message (NO DESERIALIZATION ERROR)
  - [ ] Log shows: "Broadcast execution to /topic/executions"

- [ ] **2.6 - UI Update**
  - [ ] Angular blotter refreshes
  - [ ] Order appears with status (0=NEW, 1=PARTIAL, 2=FILLED)
  - [ ] Side shows correct BUY/SELL

### PHASE 3: STATUS PROGRESSION TEST

- [ ] **3.1 - Order Status: NEW**
  - [ ] First execution report shows execType=0
  - [ ] UI displays status as "NEW"

- [ ] **3.2 - Order Status: PARTIAL (50% fill)**
  - [ ] Execute 50% of order quantity
  - [ ] cumQty = 50% of quantity, leavesQty = 50%
  - [ ] execType should be 1 (PARTIAL)
  - [ ] UI shows "PARTIAL"

- [ ] **3.3 - Order Status: FILLED (100% fill)**
  - [ ] Execute remaining 50%
  - [ ] cumQty = 100% of quantity, leavesQty = 0
  - [ ] execType should be 2 (FILLED)
  - [ ] UI shows "FILLED" (NOT "PARTIAL")

### PHASE 4: MULTIPLE ORDERS TEST

- [ ] **4.1 - Submit 5 Orders**
  - [ ] Place orders: GOOG, MSFT, IBM, AAPL, AMZN
  - [ ] All show in blotter as NEW

- [ ] **4.2 - Match All Orders**
  - [ ] All 5 orders matched
  - [ ] Statuses update: NEW → PARTIAL/FILLED

- [ ] **4.3 - Blotter Displays All**
  - [ ] 5/5 orders visible
  - [ ] Each shows correct side (BUY/SELL)
  - [ ] Each shows correct status
  - [ ] No missing orders

### PHASE 5: MARKET DATA TEST

- [ ] **5.1 - Market Data Polling**
  - [ ] pricing-service reads market-data.csv every 30 seconds
  - [ ] Log shows: "Publishing market data for [symbol]"

- [ ] **5.2 - Market Data Broadcast**
  - [ ] ws-gateway-service receives market data
  - [ ] publishes to /topic/market
  - [ ] Log shows NO deserialization errors

- [ ] **5.3 - UI Updates Bid/Ask**
  - [ ] Bid/ask prices update in UI every 30 seconds
  - [ ] Market data column visible in dashboard

### PHASE 6: ERROR HANDLING TEST

- [ ] **6.1 - Kafka Consumer Error Handling**
  - [ ] Send malformed message to Kafka topic
  - [ ] Service should NOT crash
  - [ ] ErrorHandlingDeserializer should skip it
  - [ ] Log: "Deserialization error" (still processing next message)

- [ ] **6.2 - Database Connection Failure**
  - [ ] Stop PostgreSQL
  - [ ] execution-service should log connection error
  - [ ] Should NOT crash (should retry)
  - [ ] Restart PostgreSQL
  - [ ] Should recover

- [ ] **6.3 - Kafka Broker Offline**
  - [ ] Stop Kafka
  - [ ] Services should attempt reconnect
  - [ ] Log connection timeout
  - [ ] Start Kafka
  - [ ] Should recover

### PHASE 7: PERFORMANCE TEST

- [ ] **7.1 - Rapid Fire Orders (10 in 5 seconds)**
  - [ ] All orders processed
  - [ ] No message loss
  - [ ] All appear in UI
  - [ ] Status progression correct

- [ ] **7.2 - Order Cancellation**
  - [ ] Send cancel request for order
  - [ ] Message published to "orders.cancel"
  - [ ] matching-engine removes from order book
  - [ ] Status in UI updates appropriately

## LOGGING EXPECTATIONS

### STARTUP LOGS (no errors, all should appear)

```
✓ ExecReportBuilder: Tomcat started on port [PORT]
✓ order-service: Started OrderServiceApplication
✓ execution-service: Connected to PostgreSQL
✓ ws-gateway-service: WebSocket endpoint registered
✓ pricing-service: Market data polling started
✓ matching-engine-service: In-memory order book initialized
✓ Kafka: Consumer offset committed for [topic]
```

### CRITICAL - NO ERRORS LIKE THESE

```
✗ SerializationException
✗ IllegalStateException: No type information in headers
✗ Cannot find symbol: method ordStatus()
✗ Cannot deserialize instance of...
✗ Duplicate column ord_status
```

## QUICK DEBUG COMMANDS

```bash
# Check if services are listening
netstat -ano | findstr "8081\|8082\|8083\|8084\|8085\|4200\|9876"

# Check Kafka topics
docker exec final-kafka-1 kafka-topics.sh --list --bootstrap-server localhost:9092

# Check PostgreSQL
docker exec postgres psql -U postgres -d trading_system -c "SELECT COUNT(*) FROM orders;"

# Tail service logs in real-time
Get-Content c:\Users\madha\Downloads\CMT Lab\FInal\execution-service\target\execution-service-1.0.0.jar -Wait

# Check running Java processes
Get-Process java | Select ProcessName, Id, Handles, WorkingSet
```

## SUCCESS INDICATORS

✅ **All Green When:**

1. All 6 services start with 0 errors
2. Kafka topics all created automatically
3. Order moves through NEW → PARTIAL → FILLED lifecycle
4. UI blotter shows real-time updates
5. 5/5 orders visible in live blotter
6. Side (BUY/SELL) displays correctly
7. Market data updates every 30 seconds
8. No SerializationException or type information errors

🔴 **CRITICAL FAIL If:**

- Any service fails to start
- "SerializationException" appears in logs
- Any database schema errors
- Orders don't progress through status lifecycle
- Orders missing in UI blotter
- WebSocket not connected

---

**Last Update:** Today - Post-Kafka fix
**Status:** Ready for integration testing
**Expected Duration:** 30 minutes for Phase 1-3 validation
