# JSON Payloads & Architecture Deep Dive

## 📐 System Architecture

### Complete Data Flow Diagram

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                          BACKEND SERVICES                                   │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                              │
│  ┌──────────────────┐    ┌─────────────────┐    ┌────────────────────┐   │
│  │  Order Service   │    │ Matching Engine │    │ Execution Service  │   │
│  │   (port 8081)    │───▶│   (port 8082)   │───▶│   (port 8083)      │   │
│  └──────────────────┘    └─────────────────┘    └────────────────────┘   │
│                                  │                                          │
│                                  │ TradeEvent                               │
│                                  ▼                                          │
│          ┌──────────────────────────────────────────────────┐              │
│          │    Pricing Service (port 8085 - NO, 8084)       │              │
│          │  Calculates Black-Scholes Option Prices         │              │
│          │  Publishes OptionPriceEvent                     │              │
│          └──────────────────────────────────────────────────┘              │
│                                  │                                          │
└─────────────────────────────────────────────────────────────────────────────┘
                                   │
                    (TradeEvent + OptionPriceEvent)
                                   │
                                   ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                         KAFKA BROKERS (9092)                                │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                              │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐  │
│  │   orders.n   │  │   orders.v   │  │   trades.e   │  │  options.p   │  │
│  │     (new)    │  │ (validated)  │  │ (executed)   │  │   (priced)   │  │
│  └──────────────┘  └──────────────┘  └──────────────┘  └──────────────┘  │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
                                   │
                   (WebSocket Gateway Consumes)
                                   │
                                   ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│              WebSocket Gateway Service (port 8085)                          │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                              │
│  Kafka Consumers:                    WebSocket Producers:                  │
│  ├─ TradeEventConsumer   ─────────▶  /topic/trades                        │
│  └─ OptionEventConsumer  ─────────▶  /topic/options                       │
│                                                                              │
│  Also provides:                                                             │
│  ├─ /topic/catchup          (recent market state on client connect)       │
│  └─ /app/subscribe          (client endpoint to request catch-up)         │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
                    (STOMP Protocol over WebSocket)
                                   │
                                   ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                  ANGULAR UI (Browser - localhost:4200)                      │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                              │
│  MarketFeedService (market-feed.service.ts)                               │
│  ├─ Connects to: ws://localhost:8085/ws                                   │
│  ├─ Subscribes to: /topic/trades → trades$ Observable                    │
│  ├─ Subscribes to: /topic/options → options$ Observable                  │
│  └─ Handles: Auto-reconnect on disconnect                                │
│                                                                              │
│  Components:                                                               │
│  ├─ LiveOrderBlotter    (displays trades in table)                        │
│  ├─ OptionsPricing      (displays option prices in cards)                 │
│  └─ Analytics           (summary statistics)                              │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## 📦 Exact JSON Payloads Received by UI

### What Your Friend Will See in the Browser

#### Payload 1: TradeEvent (via /topic/trades)

**When received**: Every time two orders execute and create a trade

```json
{
  "eventId": "evt-2026-04-14-001",
  "eventType": "TRADE_EXECUTED",
  "eventTime": "2026-04-14T14:50:57.123456Z",
  "execId": "exec-12345",
  "buyOrderId": "ord-buy-001",
  "buyClOrdId": "CLIENT-ORDER-001",
  "sellOrderId": "ord-sell-002",
  "sellClOrdId": "CLIENT-ORDER-002",
  "symbol": "AAPL",
  "execPrice": "150.50",
  "execQty": "100",
  "buyLeavesQty": "50",
  "buyCumQty": "150",
  "sellLeavesQty": "0",
  "sellCumQty": "250",
  "matchedAt": "2026-04-14T14:50:57.120000Z"
}
```

**What to display in UI**:

```
│ DateTime       │ Symbol │ BuyOrdId     │ SellOrdId    │ Price    │ Qty │
├────────────────┼────────┼──────────────┼──────────────┼──────────┼─────┤
│ 04/14 14:50:57 │ AAPL   │ CLIENT-001   │ CLIENT-002   │ $150.50  │ 100 │
```

---

#### Payload 2: OptionPriceEvent (via /topic/options)

**When received**: After each trade, pricing service calculates 2 option events (call + put)

```json
{
  "eventId": "evt-2026-04-14-opt-001",
  "eventType": "OPTION_PRICED",
  "eventTime": "2026-04-14T14:50:57.123456Z",
  "symbol": "AAPL",
  "contractId": "AAPL-CALL-150-2026-05-15",
  "spotPrice": "150.50",
  "callPrice": "5.25",
  "putPrice": "3.75",
  "calculatedAt": "2026-04-14T14:50:57.120000Z"
}
```

**Example for PUT option**:

```json
{
  "eventId": "evt-2026-04-14-opt-002",
  "eventType": "OPTION_PRICED",
  "eventTime": "2026-04-14T14:50:57.124567Z",
  "symbol": "AAPL",
  "contractId": "AAPL-PUT-150-2026-05-15",
  "spotPrice": "150.50",
  "callPrice": null,
  "putPrice": "3.75",
  "calculatedAt": "2026-04-14T14:50:57.120000Z"
}
```

---

#### Payload 3: Catch-up Data (via /topic/catchup)

**When received**: When client first connects (automatic)

```json
{
  "type": "CATCH_UP",
  "trades": [
    {
      "eventId": "evt-001",
      "eventType": "TRADE_EXECUTED",
      "eventTime": "2026-04-14T14:40:00.000000Z",
      "execId": "exec-10001",
      "symbol": "AAPL",
      "execPrice": "149.00",
      "execQty": "50",
      ...other trade fields...
    },
    {
      "eventId": "evt-002",
      "eventType": "TRADE_EXECUTED",
      "eventTime": "2026-04-14T14:45:00.000000Z",
      "execId": "exec-10002",
      "symbol": "GOOGL",
      "execPrice": "140.25",
      "execQty": "75",
      ...other trade fields...
    }
  ],
  "options": [
    {
      "eventId": "evt-opt-001",
      "symbol": "AAPL",
      "spotPrice": "150.50",
      "callPrice": "5.25",
      "putPrice": "3.75",
      ...other option fields...
    }
  ]
}
```

---

## 🔌 How WebSocket Messages Actually Look

### Raw STOMP Message (What's transmitted over wire)

#### Message 1: CONNECT (Browser initiates)

```
CONNECT
accept-version:1.0,1.1,1.2
heart-beat:10000,10000

^@
```

#### Message 2: CONNECTED (Server responds)

```
CONNECTED
version:1.2
heart-beat:0,0
server:spring-messaging-5.3.20

^@
```

#### Message 3: SUBSCRIBE to /topic/trades (Browser subscribes)

```
SUBSCRIBE
id:0
destination:/topic/trades

^@
```

#### Message 4: MESSAGE (Server sends trade event)

```
MESSAGE
subscription:0
message-id:123
destination:/topic/trades
content-type:application/json

{"eventId":"evt-001","symbol":"AAPL","execPrice":"150.50",...}
^@
```

---

## 🎯 Connection Lifecycle

### Step-by-step what happens when UI loads

```
1. Browser loads http://localhost:4200
   │
   └─▶ Component ngOnInit()
       │
       └─▶ MarketFeedService injects automatically
           │
           └─▶ MarketFeedService.initializeStompClient()
               │
               └─▶ Opens WebSocket: ws://localhost:8085/ws
                   │
                   └─▶ STOMP handshake happens
                       │
                       └─▶ rxStomp.activate()
                           │
                           ├─▶ STOMP CONNECT frame sent
                           │   │
                           │   └─▶ Server responds CONNECTED ✅
                           │
                           └─▶ subscribeToTopics()
                               │
                               ├─▶ SUBSCRIBE /topic/trades
                               │   │
                               │   └─▶ Ready to receive tradeEvents
                               │
                               └─▶ SUBSCRIBE /topic/options
                                   │
                                   └─▶ Ready to receive optionEvents

2. Server receives subscription
   │
   └─▶ Sends catch-up data via /topic/catchup
       │
       └─▶ Client receives recent trade history
           │
           └─▶ Component renders initial trades/options
               │
               └─▶ UI updates ✅ (users see data!)

3. Real-time updates flow
   │
   ├─▶ Trade happens → published to Kafka → broadcast to /topic/trades
   │   │
   │   └─▶ Component.trades$ emits → template updates
   │
   └─▶ Option calculated → published to Kafka → broadcast to /topic/options
       │
       └─▶ Component.options$ emits → template updates
```

---

## 🔄 Event Processing Timeline

### Real-world example with timing

```
Time     Component              Event             Details
────────────────────────────────────────────────────────────
14:50:00  Order Service          NewOrderEvent     User: BUY 100 AAPL @ 150.50
          │
14:50:01  Matching Engine        TradeEvent        Matched with existing SELL order
          │                       ├─ execId: exec-123
          │                       ├─ symbol: AAPL
          │                       └─ execPrice: 150.50
          │
14:50:02  Kafka broadcasts ┐
          to /topic/trades │
          │                └─▶ Browser receives TradeEvent
          │                    │
          │                    └─▶ Angular updates display
          │                        UI shows: "AAPL 100 @ $150.50" ✅
          │
14:50:03  Pricing Service        OptionPriceEvent   Calc Call option
          │                       ├─ symbol: AAPL
          │                       ├─ callPrice: 5.25
          │                       └─ contractId: AAPL-C-150-...
          │
14:50:04  Pricing Service        OptionPriceEvent   Calc Put option
          │                       ├─ symbol: AAPL
          │                       ├─ putPrice: 3.75
          │                       └─ contractId: AAPL-P-150-...
          │
14:50:05  Kafka broadcasts ┐
          to /topic/options│
          │                └─▶ Browser receives 2x OptionPriceEvents
          │                    │
          │                    └─▶ Angular updates options display
          │                        UI shows option prices ✅
```

---

## 📝 TypeScript Integration Example

### How events flow through Angular code

```typescript
// Step 1: Service receives raw WebSocket message
private subscribeToTopics(): void {
  this.rxStomp.watch('/topic/trades').subscribe((msg: any) => {
    // msg.body is a raw JSON string
    console.log('Raw message:', msg.body);
    // Output: {"eventId":"evt-001","symbol":"AAPL",...}

    // Step 2: Parse JSON to TradeEvent
    const trade = JSON.parse(msg.body) as TradeEvent;
    console.log('Parsed trade:', trade);
    // Output: TradeEvent { eventId: "evt-001", symbol: "AAPL", ... }

    // Step 3: Emit through Subject
    this.tradesSubject.next(trade);
    // Triggers all subscribers to trades$
  });
}

// Step 4: Component subscribes
export class TradingComponent implements OnInit {
  trades: TradeEvent[] = [];

  constructor(private marketFeedService: MarketFeedService) {}

  ngOnInit() {
    this.marketFeedService.trades$.subscribe((trade: TradeEvent) => {
      console.log('New trade received in component:', trade);

      // Step 5: Update component state
      this.trades.push(trade);

      // Step 6: Template automatically re-renders
      // *ngFor="let trade of trades" loop updates in HTML
    });
  }
}

// Step 7: Template renders the data
// <p>{{ trade.symbol }} @ {{ trade.execPrice }}</p>
// Output in HTML: <p>AAPL @ 150.50</p>
```

---

## 🧪 Testing WebSocket Locally

### Manual Test 1: Check Connection

Open browser console and run:

```javascript
// Test 1: Verify WebSocket port is open
try {
  const ws = new WebSocket("ws://localhost:8085/ws");
  ws.onopen = () => {
    console.log("✅ WebSocket connected successfully!");
    ws.close();
  };
  ws.onerror = () => {
    console.log("❌ WebSocket connection failed");
  };
} catch (e) {
  console.log("❌ Error:", e.message);
}
```

### Manual Test 2: Subscribe to events

```bash
# Terminal 1: Watch Kafka topic for trades
kafka-console-consumer --bootstrap-servers localhost:9092 \
  --topic trades.executed \
  --from-beginning \
  --property print.value=true \
  --property key.separator=":"

# Output will show each TradeEvent as JSON:
# {
#   "eventId": "evt-001",
#   "symbol": "AAPL",
#   ...
# }
```

### Manual Test 3: Send test trade

```bash
# Terminal 2: Publish a test trade to Kafka
echo '{
  "eventId": "test-evt-001",
  "eventType": "TRADE_EXECUTED",
  "eventTime": "2026-04-14T15:00:00.000000Z",
  "execId": "test-exec-001",
  "symbol": "TEST",
  "execPrice": "100.00",
  "execQty": "50"
}' | kafka-console-producer --broker-list localhost:9092 \
  --topic trades.executed

# UI should receive and display this event in real-time!
```

---

## 🚨 Debugging Common Issues

### Issue: Events not appearing in UI

**Checklist**:

```
1. Is ng serve running?
   └─ Check: Terminal shows "ng serve is listening"

2. Is WebSocket connected?
   └─ Check: Browser console shows [STOMP] messages with "CONNECTED"
   └─ Or: Open DevTools → Network → WS tab → verify connection exists

3. Is Kafka running?
   └─ Check: kafka-console-consumer can see events in topic
   └─ Or: In terminal: kafka-topics --list confirms topics exist

4. Is WebSocket gateway running?
   └─ Check: curl http://localhost:8085 doesn't refuse connection
   └─ Or: Check service logs for errors

5. Are events being published?
   └─ Check: kafka-console-consumer --topic trades.executed shows events
   └─ Or: Verify order matching engine is running
```

### Debug in Browser Console

```javascript
// Add this to any component to see live events
constructor(private marketFeedService: MarketFeedService) {
  this.marketFeedService.trades$.subscribe(t => {
    console.log('[TRADE]', t.symbol, t.execPrice, t.execQty);
  });

  this.marketFeedService.options$.subscribe(o => {
    console.log('[OPTION]', o.symbol, 'Call:', o.callPrice, 'Put:', o.putPrice);
  });

  this.marketFeedService.connectionStatus$.subscribe(s => {
    console.log('[CONNECTION]', s);
  });
}
```

---

## 📊 Performance Metrics

### Expected Performance

| Metric                | Value      | Notes                             |
| --------------------- | ---------- | --------------------------------- |
| WebSocket Latency     | 5-50ms     | From Kafka broker to browser      |
| Message Size (Trade)  | ~500 bytes | JSON serialized                   |
| Message Size (Option) | ~400 bytes | JSON serialized                   |
| Max TPS (Trades/sec)  | 1000+      | Depends on Kafka capacity         |
| UI Rendering Time     | <100ms     | Modern browsers with < 100 trades |
| Memory per trade      | ~1KB       | Rough estimate                    |
| Auto-reconnect delay  | 5 seconds  | Configurable in service           |

### Optimization Tips for Your Friend

```typescript
// ✅ Good: Limit in-memory trades
this.trades = this.trades.slice(-100);  // Keep only last 100

❌ Bad:
this.trades.push(trade);  // Unbounded growth → memory leak

✅ Good: Use trackBy
<tr *ngFor="let trade of trades; trackBy: trackByExecId">

❌ Bad:
<tr *ngFor="let trade of trades">  // Re-renders all rows on change

✅ Good: Unsubscribe on destroy
private destroy$ = new Subject<void>();

ngOnInit() {
  this.marketFeedService.trades$
    .pipe(takeUntil(this.destroy$))
    .subscribe(...);
}

ngOnDestroy() {
  this.destroy$.next();
  this.destroy$.complete();
}
```

---

**Last Updated**: April 14, 2026
