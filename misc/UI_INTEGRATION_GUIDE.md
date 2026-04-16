# Trading Platform UI Integration Guide

## 📋 Overview

This guide explains how the Angular UI integrates with the backend trading system via **Kafka** and **WebSocket**. The UI is **communication-agnostic**—it connects to a WebSocket gateway that broadcasts real-time market data. Your friend can modernize the UI styling and components without touching the backend integration logic.

---

## 🏗️ Architecture

### Data Flow

```
Backend Services (Kafka Topics)
        ↓
   Kafka Brokers (localhost:9092)
        ↓
 WebSocket Gateway Service (port 8085)
        ↓
    WebSocket Broker (STOMP Protocol)
        ↓
  Angular UI (localhost:4200)
```

### Key Components

1. **Backend Services** → Publish events to Kafka topics
2. **WebSocket Gateway** → Listens to Kafka and broadcasts via WebSocket
3. **Angular UI** → Connects via STOMP and receives real-time updates
4. **STOMP Protocol** → Text-based messaging protocol over WebSocket

---

## 🔗 Connection Details

### WebSocket Gateway Configuration

- **URL**: `http://localhost:8085/ws`
- **Protocol**: STOMP over WebSocket
- **Port**: 8085
- **Library**: SockJS + STOMP

### Connection Parameters

```typescript
// From market-feed.service.ts
this.rxStomp.configure({
  webSocketFactory: () => new SockJS("http://localhost:8085/ws"),
  reconnectDelay: 5000, // Reconnect every 5 seconds if disconnected
  heartbeatIncoming: 4000, // Expect heartbeat every 4 seconds
  heartbeatOutgoing: 4000, // Send heartbeat every 4 seconds
});
```

### Important Notes

- The UI **automatically reconnects** if WebSocket connection drops
- All reconnection is handled transparently by RxStomp
- Your friend only needs to ensure WebSocket gateway is running on port 8085

---

## 📡 Kafka Topics and WebSocket Subscriptions

### Topics Published by Backend

These Kafka topics carry market events:

| Kafka Topic        | Description                          | WebSocket Topic     | Event Frequency                |
| ------------------ | ------------------------------------ | ------------------- | ------------------------------ |
| `orders.new`       | New orders from FIX Gateway          | ❌ Not broadcast    | Per new order                  |
| `orders.validated` | Orders validated by order service    | ❌ Not broadcast    | Per validated order            |
| `trades.executed`  | Executed trades from matching engine | ✅ `/topic/trades`  | Per trade execution            |
| `options.priced`   | Option prices calculated             | ✅ `/topic/options` | Per trade (2 events: call+put) |
| `executions.ack`   | Execution confirmations              | ❌ Not broadcast    | Per execution                  |
| `orders.cancel`    | Order cancellations                  | ❌ Not broadcast    | Per cancellation               |
| `orders.replace`   | Order replacements                   | ❌ Not broadcast    | Per replacement                |
| `orders.rejected`  | Rejected orders                      | ❌ Not broadcast    | Per rejection                  |

### UI Subscriptions (What the UI Receives)

```typescript
// From market-feed.service.ts

// Topic 1: Real-time trades
this.rxStomp.watch("/topic/trades").subscribe((msg) => {
  const trade = JSON.parse(msg.body) as TradeEvent;
  this.tradesSubject.next(trade);
});

// Topic 2: Real-time option prices
this.rxStomp.watch("/topic/options").subscribe((msg) => {
  const option = JSON.parse(msg.body) as OptionPriceEvent;
  this.optionsSubject.next(option);
});
```

### Catch-up Data on Connect

When a new client connects, it receives recent market state:

```typescript
// Client sends subscribe request
this.rxStomp.publish({
  destination: "/app/subscribe",
});

// Server responds with catch-up data
this.rxStomp.watch("/topic/catchup").subscribe((msg) => {
  const catchUp = JSON.parse(msg.body);
  // catchUp.trades = last 100 trades
  // catchUp.options = latest option prices by symbol
});
```

---

## 📊 Event Data Models

### TradeEvent

**Kafka Topic**: `trades.executed`  
**WebSocket Broadcast**: `/topic/trades`

```typescript
interface TradeEvent {
  eventId: string; // Unique event ID
  eventType: string; // "TRADE_EXECUTED"
  eventTime: string; // ISO-8601: "2026-04-14T14:50:57.123456Z"

  execId: string; // Trade execution ID
  buyOrderId: string; // Buy order ID
  buyClOrdId: string; // Buy order client ID
  sellOrderId: string; // Sell order ID
  sellClOrdId: string; // Sell order client ID

  symbol: string; // e.g., "AAPL"
  execPrice: number; // Execution price (e.g., 150.50)
  execQty: number; // Execution quantity (e.g., 100)

  buyLeavesQty: number; // Remaining qty on buy order
  buyCumQty: number; // Cumulative filled qty on buy order

  sellLeavesQty: number; // Remaining qty on sell order
  sellCumQty: number; // Cumulative filled qty on sell order

  matchedAt: string; // Timestamp when matched (ISO-8601)
}
```

**Example JSON**:

```json
{
  "eventId": "evt-2026-04-14-001",
  "eventType": "TRADE_EXECUTED",
  "eventTime": "2026-04-14T14:50:57.123456Z",
  "execId": "exec-12345",
  "buyOrderId": "ord-buy-001",
  "buyClOrdId": "CLORD-001",
  "sellOrderId": "ord-sell-002",
  "sellClOrdId": "CLORD-002",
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

### OptionPriceEvent

**Kafka Topic**: `options.priced`  
**WebSocket Broadcast**: `/topic/options`

```typescript
interface OptionPriceEvent {
  eventId: string; // Unique event ID
  eventType: string; // "OPTION_PRICED"
  eventTime: string; // ISO-8601: "2026-04-14T14:50:57.123456Z"

  symbol: string; // Underlying symbol (e.g., "AAPL")
  contractId: string; // Option contract ID

  spotPrice: number; // Current underlying price (e.g., 150.50)
  callPrice: number; // Call option price (e.g., 5.25)
  putPrice: number; // Put option price (e.g., 3.75)

  calculatedAt: string; // When calculated (ISO-8601)
}
```

**Example JSON**:

```json
{
  "eventId": "evt-2026-04-14-opt-001",
  "eventType": "OPTION_PRICED",
  "eventTime": "2026-04-14T14:50:57.123456Z",
  "symbol": "AAPL",
  "contractId": "AAPL-C-150-2026-05",
  "spotPrice": "150.50",
  "callPrice": "5.25",
  "putPrice": "3.75",
  "calculatedAt": "2026-04-14T14:50:57.120000Z"
}
```

---

## 🎯 Current UI Components

### 1. Live Order Blotter (`/screens/live-order-blotter`)

**Purpose**: Display real-time executed trades  
**Data Source**: `/topic/trades` (WebSocket)  
**Displays**:

- Order IDs
- Buy/Sell side
- Symbol
- Price
- Quantity
- Date/Time (formatted as MM/DD HH:MM:SS)

**Key Files**:

- `live-order-blotter.component.ts` - Component logic
- `live-order-blotter.component.html` - Template
- `live-order-blotter.component.css` - Styling

**Data Binding**:

```typescript
// Component subscribes to trades
this.marketFeedService.trades$.subscribe((trade) => {
  this.trades.push(trade);
  // Keep last 100 trades (scroll optimization)
  if (this.trades.length > 100) {
    this.trades.shift();
  }
});
```

### 2. Options Pricing (`/screens/options-pricing`)

**Purpose**: Display live option prices for different symbols  
**Data Source**: `/topic/options` (WebSocket)  
**Displays**:

- Symbol
- Spot Price
- Call Price
- Put Price
- Calculated At (date/time)

**Key Files**:

- `options-pricing.component.ts` - Component logic
- `options-pricing.component.html` - Template
- `options-pricing.component.css` - Styling

**Data Binding**:

```typescript
// Component subscribes to option prices
this.marketFeedService.options$.subscribe((option) => {
  this.optionPrices[option.symbol] = option;
});
```

### 3. Analytics Dashboard (`/screens/analytics`)

**Purpose**: Summary statistics (can be enhanced)  
**Current State**: Basic structure

---

## 🔧 Service Architecture

### MarketFeedService

**Location**: `src/app/core/services/market-feed.service.ts`

**Key Methods**:

```typescript
// Get trade stream
trades$: Observable<TradeEvent>;

// Get option price stream
options$: Observable<OptionPriceEvent>;

// Get connection status
connectionStatus$: Observable<string>; // "CONNECTED" or "DISCONNECTED"

// Disconnect from WebSocket (rarely needed)
disconnect(): void;

// Get current connection status
getConnectionStatus(): Observable<string>;
```

**Usage in Components**:

```typescript
constructor(private marketFeedService: MarketFeedService) {}

ngOnInit() {
  // Subscribe to trades
  this.marketFeedService.trades$.subscribe(trade => {
    // Handle new trade
  });

  // Subscribe to options
  this.marketFeedService.options$.subscribe(option => {
    // Handle new option price
  });

  // Monitor connection
  this.marketFeedService.connectionStatus$.subscribe(status => {
    console.log('WebSocket status:', status);
  });
}
```

### OrderStoreService

**Location**: `src/app/core/services/order-store.service.ts`

**Purpose**: Store and manage UI state for trades and options

---

## 🚀 Development Setup for Your Friend

### Prerequisites

1. **Node.js** (v18+)
2. **Angular CLI** v17+
3. **Backend Services Running**:
   - Kafka broker on `localhost:9092`
   - WebSocket Gateway on `port 8085`

### Running the UI Locally

```bash
# Navigate to UI directory
cd UI/trading-ui

# Install dependencies
npm install

# Start development server
ng serve --open

# UI will be available at http://localhost:4200
```

### Important Ports

| Service           | Port | URL                      |
| ----------------- | ---- | ------------------------ |
| Angular UI        | 4200 | `http://localhost:4200`  |
| WebSocket Gateway | 8085 | `ws://localhost:8085/ws` |
| Kafka Broker      | 9092 | `localhost:9092`         |

---

## 🎨 What Your Friend Can Improve

Your friend can focus on **styling and UX** without touching backend integration:

### Safe to Modify

✅ HTML templates (`*.component.html`)  
✅ CSS/SCSS styling (`*.component.css`)  
✅ Angular component logic (`*.component.ts`) - display/filtering logic  
✅ Add new UI components  
✅ Add charts/graphs  
✅ Improve responsive design  
✅ Add table sorting/filtering  
✅ Add dark mode

### DO NOT Modify

❌ `market-feed.service.ts` - WebSocket integration  
❌ Kafka topic names in consumers  
❌ Event model interfaces unless backend changes them  
❌ WebSocket connection configuration

---

## 📐 Critical Integration Points (DO NOT BREAK)

### 1. WebSocket Topic Names

These MUST match backend configuration:

```typescript
"/topic/trades"; // Trades from Kafka topic: trades.executed
"/topic/options"; // Options from Kafka topic: options.priced
"/topic/catchup"; // Catch-up data on client connect
```

### 2. Event Model Fields

The UI expects these exact fields in events (case-sensitive):

**TradeEvent**:

- `execId`, `symbol`, `execPrice`, `execQty`
- `buyClOrdId`, `sellClOrdId`
- `eventTime` (ISO-8601 string)

**OptionPriceEvent**:

- `symbol`, `spotPrice`, `callPrice`, `putPrice`
- `eventTime` (ISO-8601 string)

### 3. Service Injection

Components MUST inject `MarketFeedService`:

```typescript
constructor(private marketFeedService: MarketFeedService) {}
```

---

## 📚 File Structure Reference

```
UI/trading-ui/src/
├── app/
│   ├── core/
│   │   ├── models/
│   │   │   ├── trade-event.model.ts          ← TypeScript interface
│   │   │   └── option-price-event.model.ts   ← TypeScript interface
│   │   └── services/
│   │       ├── market-feed.service.ts        ← WebSocket integration (DO NOT MODIFY)
│   │       ├── order-store.service.ts        ← State management
│   │       └── api-client.service.ts         ← API calls (if needed)
│   ├── screens/
│   │   ├── live-order-blotter/
│   │   │   ├── live-order-blotter.component.ts
│   │   │   ├── live-order-blotter.component.html
│   │   │   └── live-order-blotter.component.css
│   │   ├── options-pricing/
│   │   │   ├── options-pricing.component.ts
│   │   │   ├── options-pricing.component.html
│   │   │   └── options-pricing.component.css
│   │   └── analytics/
│   │       ├── analytics.component.ts
│   │       ├── analytics.component.html
│   │       └── analytics.component.css
│   ├── app.component.ts                      ← Main app component
│   ├── app.routes.ts                         ← Route definitions
│   └── app.config.ts                         ← Global config
├── index.html
└── styles.css                                ← Global styles
```

---

## 🔄 Real-world Data Flow Example

### Scenario: Stock Trade Execution

```
1. ORDER-SERVICE
   └─→ Publishes NewOrderEvent to orders.new

2. MATCHING-ENGINE
   └─→ Matches orders, publishes TradeEvent to trades.executed

3. KAFKA BROKER
   └─→ trades.executed topic receives TradeEvent

4. WEBSOCKET-GATEWAY
   └─→ Consumes from trades.executed
   └─→ Broadcasts to /topic/trades via WebSocket

5. ANGULAR UI
   └─→ Receives TradeEvent via RxStomp
   └─→ MarketFeedService.trades$ emits event
   └─→ Component updates display
   └─→ User sees new trade in Live Order Blotter

6. PRICING-SERVICE
   └─→ Consumes from trades.executed
   └─→ Calculates Black-Scholes prices
   └─→ Publishes OptionPriceEvent to options.priced

7. WEBSOCKET-GATEWAY
   └─→ Consumes from options.priced
   └─→ Broadcasts to /topic/options via WebSocket

8. ANGULAR UI
   └─→ Receives OptionPriceEvent
   └─→ MarketFeedService.options$ emits event
   └─→ Component updates options display
   └─→ User sees new option prices
```

---

## 🐛 Debugging Tips for Your Friend

### Check WebSocket Connection

```typescript
// In any component
constructor(private marketFeedService: MarketFeedService) {}

ngOnInit() {
  this.marketFeedService.connectionStatus$.subscribe(status => {
    console.log('WebSocket Status:', status);
  });
}
```

### Check Browser Console

1. Open Chrome DevTools (F12)
2. Go to **Console** tab
3. Look for `[STOMP]` messages showing connection status
4. Check **Network** tab → **WS** filter to see WebSocket messages

### Verify Backend is Running

```bash
# Check if WebSocket gateway is listening
curl http://localhost:8085

# Check if Kafka is running
kafka-console-consumer --bootstrap-servers localhost:9092 \
  --topic trades.executed --from-beginning
```

### Common Issues

| Issue                             | Solution                                          |
| --------------------------------- | ------------------------------------------------- |
| "Cannot connect to WebSocket"     | Ensure ws-gateway-service is running on port 8085 |
| No trades/options appearing       | Check Kafka broker is running on localhost:9092   |
| Events not parsing                | Verify event JSON matches TypeScript interfaces   |
| Timestamps showing "Invalid Date" | Ensure eventTime is ISO-8601 string format        |

---

## 📋 Quick Checklist for New UI Development

- [ ] Install dependencies: `npm install`
- [ ] Verify backend services are running (Kafka, WebSocket Gateway)
- [ ] Test WebSocket connection in browser console
- [ ] Create new components as needed
- [ ] Use MarketFeedService for trades/options
- [ ] DO NOT modify market-feed.service.ts
- [ ] Test in development: `ng serve`
- [ ] Build for production: `ng build --prod`
- [ ] Verify trades and options display correctly

---

## 📞 Support & Questions

If your friend has questions:

1. **WebSocket connection issues** → Check WebSocket Gateway logs
2. **Missing data** → Verify Kafka topics have events
3. **Component logic** → Any Angular component can be modified safely
4. **Styling** → CSS/SCSS can be freely modified
5. **Adding new components** → Follow existing patterns in live-order-blotter

---

## 🎓 Additional Resources

- **STOMP Protocol**: http://stomp.github.io/
- **RxStomp Documentation**: https://stomp-js.github.io/
- **Angular 17**: https://angular.io/docs
- **TypeScript**: https://www.typescriptlang.org/

---

**Last Updated**: April 14, 2026  
**Backend Version**: Java 21 + Spring Boot 3.2.4  
**Frontend Version**: Angular 17
