# UI Development Quick Reference

## 🚀 Fast Onboarding for Your Friend

This is a cheat sheet with code examples to get started immediately.

---

## 1️⃣ Starting the UI

```bash
cd UI/trading-ui
npm install
ng serve --open
```

✅ UI will be available at `http://localhost:4200`

---

## 2️⃣ Understanding the Data Flow

### WebSocket Topic Map

```
Backend Event            Kafka Topic           WebSocket Topic      Browser Receives
─────────────────────────────────────────────────────────────────────────────────
Trade Execution   →   trades.executed    →    /topic/trades      →   TradeEvent
Option Pricing    →   options.priced     →    /topic/options     →   OptionPriceEvent
```

---

## 3️⃣ Using MarketFeedService in Components

### Template Example

```html
<!-- Component receives trades and filters them -->
<div *ngFor="let trade of (marketFeedService.trades$ | async) as trades">
  <p>{{ trade.symbol }} @ {{ trade.execPrice | currency }}</p>
  <p>{{ formatDateTime(trade.eventTime) }}</p>
</div>
```

### Component TypeScript Example

```typescript
import { Component, OnInit } from "@angular/core";
import { MarketFeedService } from "../core/services/market-feed.service";
import { TradeEvent } from "../core/models/trade-event.model";

@Component({
  selector: "app-my-trades-view",
  templateUrl: "./my-trades-view.component.html",
  styleUrls: ["./my-trades-view.component.css"],
})
export class MyTradesComponent implements OnInit {
  trades: TradeEvent[] = [];
  connectionStatus: string = "DISCONNECTED";

  // ✅ Inject the service
  constructor(private marketFeedService: MarketFeedService) {}

  ngOnInit() {
    // ✅ Subscribe to trades
    this.marketFeedService.trades$.subscribe((trade: TradeEvent) => {
      this.trades.push(trade);
      // Keep only last 100 trades
      if (this.trades.length > 100) {
        this.trades.shift();
      }
    });

    // ✅ Monitor connection status
    this.marketFeedService.connectionStatus$.subscribe((status) => {
      this.connectionStatus = status;
      console.log("Connection:", status);
    });
  }

  // ✅ Format ISO-8601 to readable date
  formatDateTime(isoString: string): string {
    const date = new Date(isoString);
    const month = String(date.getMonth() + 1).padStart(2, "0");
    const day = String(date.getDate()).padStart(2, "0");
    const hours = String(date.getHours()).padStart(2, "0");
    const minutes = String(date.getMinutes()).padStart(2, "0");
    const seconds = String(date.getSeconds()).padStart(2, "0");
    return `${month}/${day} ${hours}:${minutes}:${seconds}`;
  }
}
```

---

## 4️⃣ Key Event Models

### TradeEvent Interface

```typescript
interface TradeEvent {
  eventId: string; // unique ID
  eventType: string; // "TRADE_EXECUTED"
  eventTime: string; // ISO-8601: "2026-04-14T14:50:57.123456Z"

  execId: string; // trade execution ID
  symbol: string; // "AAPL", "GOOGL", etc.
  execPrice: string; // "150.50"
  execQty: string; // "100"

  buyClOrdId: string; // buyer's order ID
  sellClOrdId: string; // seller's order ID

  buyLeavesQty: string; // remaining qty on buy side
  buyCumQty: string; // total filled on buy side
  sellLeavesQty: string; // remaining qty on sell side
  sellCumQty: string; // total filled on sell side

  matchedAt: string; // match timestamp (ISO-8601)
}
```

### OptionPriceEvent Interface

```typescript
interface OptionPriceEvent {
  eventId: string; // unique ID
  eventType: string; // "OPTION_PRICED"
  eventTime: string; // ISO-8601: "2026-04-14T14:50:57.123456Z"

  symbol: string; // underlying symbol
  contractId: string; // option contract ID

  spotPrice: string; // underlying current price
  callPrice: string; // call option price
  putPrice: string; // put option price

  calculatedAt: string; // when calculated (ISO-8601)
}
```

---

## 5️⃣ Building Common UI Patterns

### Pattern 1: Real-time Data Table

```html
<!-- HTML Template -->
<div class="connection-status" [ngClass]="connectionStatus">
  {{ connectionStatus }}
</div>

<table class="trades-table">
  <thead>
    <tr>
      <th>Time</th>
      <th>Symbol</th>
      <th>Buy Order</th>
      <th>Sell Order</th>
      <th>Price</th>
      <th>Quantity</th>
    </tr>
  </thead>
  <tbody>
    <tr
      *ngFor="let trade of trades; let i = index"
      [ngClass]="{ 'new-row': i === trades.length - 1 }"
    >
      <td>{{ formatDateTime(trade.eventTime) }}</td>
      <td><strong>{{ trade.symbol }}</strong></td>
      <td>{{ trade.buyClOrdId }}</td>
      <td>{{ trade.sellClOrdId }}</td>
      <td class="price">{{ trade.execPrice | currency }}</td>
      <td class="qty">{{ trade.execQty }}</td>
    </tr>
  </tbody>
</table>
```

```css
/* Styling */
.connection-status {
  padding: 10px;
  font-weight: bold;
  border-radius: 4px;
}

.connection-status.CONNECTED {
  background-color: #4caf50;
  color: white;
}

.connection-status.DISCONNECTED {
  background-color: #f44336;
  color: white;
}

.trades-table {
  width: 100%;
  border-collapse: collapse;
  margin-top: 20px;
}

.trades-table thead {
  background-color: #f5f5f5;
  font-weight: bold;
}

.trades-table th,
.trades-table td {
  padding: 12px;
  text-align: left;
  border-bottom: 1px solid #ddd;
}

.trades-table tbody tr:hover {
  background-color: #f9f9f9;
}

.trades-table tbody tr.new-row {
  background-color: #fff3cd; /* Highlight new rows */
}

.price {
  color: #2196f3;
  font-weight: bold;
}

.qty {
  text-align: right;
}
```

### Pattern 2: Options Price Card

```html
<!-- HTML Template -->
<div class="options-grid">
  <div *ngFor="let symbol of getSymbols()" class="option-card">
    <div class="option-header">
      <h3>{{ symbol }}</h3>
      <span class="timestamp"
        >{{ formatDateTime(optionPrices[symbol]?.eventTime) }}</span
      >
    </div>

    <div class="option-body">
      <div class="price-item">
        <label>Spot Price</label>
        <p class="price-value">
          {{ optionPrices[symbol]?.spotPrice | currency }}
        </p>
      </div>

      <div class="price-item call">
        <label>Call Price</label>
        <p class="price-value">
          {{ optionPrices[symbol]?.callPrice | currency }}
        </p>
      </div>

      <div class="price-item put">
        <label>Put Price</label>
        <p class="price-value">
          {{ optionPrices[symbol]?.putPrice | currency }}
        </p>
      </div>
    </div>
  </div>
</div>
```

```typescript
// Component TypeScript
export class OptionsPricingComponent implements OnInit {
  optionPrices: { [symbol: string]: OptionPriceEvent } = {};

  constructor(private marketFeedService: MarketFeedService) {}

  ngOnInit() {
    this.marketFeedService.options$.subscribe((option: OptionPriceEvent) => {
      this.optionPrices[option.symbol] = option;
    });
  }

  getSymbols(): string[] {
    return Object.keys(this.optionPrices);
  }

  formatDateTime(isoString: string): string {
    const date = new Date(isoString);
    const month = String(date.getMonth() + 1).padStart(2, "0");
    const day = String(date.getDate()).padStart(2, "0");
    const hours = String(date.getHours()).padStart(2, "0");
    const minutes = String(date.getMinutes()).padStart(2, "0");
    return `${month}/${day} ${hours}:${minutes}`;
  }
}
```

```css
/* Styling */
.options-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(300px, 1fr));
  gap: 20px;
  padding: 20px;
}

.option-card {
  border: 1px solid #ddd;
  border-radius: 8px;
  overflow: hidden;
  box-shadow: 0 2px 4px rgba(0, 0, 0, 0.1);
  transition: transform 0.2s;
}

.option-card:hover {
  transform: translateY(-5px);
  box-shadow: 0 4px 8px rgba(0, 0, 0, 0.2);
}

.option-header {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  color: white;
  padding: 15px;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.option-header h3 {
  margin: 0;
  font-size: 1.5em;
}

.timestamp {
  font-size: 0.8em;
  opacity: 0.9;
}

.option-body {
  padding: 20px;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 15px;
}

.price-item {
  text-align: center;
  padding: 10px;
  border-radius: 4px;
  background-color: #f9f9f9;
}

.price-item label {
  display: block;
  font-size: 0.9em;
  color: #666;
  margin-bottom: 5px;
}

.price-value {
  margin: 0;
  font-size: 1.3em;
  font-weight: bold;
  color: #333;
}

.price-item.call {
  background-color: #e8f5e9; /* Light green */
}

.price-item.call .price-value {
  color: #2e7d32;
}

.price-item.put {
  background-color: #ffebee; /* Light red */
}

.price-item.put .price-value {
  color: #c62828;
}
```

---

## 6️⃣ Common Utilities

### Date/Time Formatting

```typescript
formatDateTime(isoString: string): string {
  const date = new Date(isoString);
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  const hours = String(date.getHours()).padStart(2, '0');
  const minutes = String(date.getMinutes()).padStart(2, '0');
  const seconds = String(date.getSeconds()).padStart(2, '0');
  return `${month}/${day} ${hours}:${minutes}:${seconds}`;
}

formatTime(isoString: string): string {
  const date = new Date(isoString);
  const hours = String(date.getHours()).padStart(2, '0');
  const minutes = String(date.getMinutes()).padStart(2, '0');
  const seconds = String(date.getSeconds()).padStart(2, '0');
  return `${hours}:${minutes}:${seconds}`;
}

formatDate(isoString: string): string {
  const date = new Date(isoString);
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  const year = date.getFullYear();
  return `${month}/${day}/${year}`;
}
```

### Currency Formatting (Alternative to Angular pipe)

```typescript
formatPrice(price: string | number): string {
  return new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency: 'USD',
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  }).format(Number(price));
}
```

### Array Limiting (Keep only recent items)

```typescript
limitArray<T>(array: T[], maxLength: number): T[] {
  if (array.length > maxLength) {
    return array.slice(-maxLength);
  }
  return array;
}

// Usage
this.marketFeedService.trades$.subscribe(trade => {
  this.trades.push(trade);
  this.trades = this.limitArray(this.trades, 100);
});
```

---

## 7️⃣ DO's and DON'Ts

### ✅ DO's

✅ Modify HTML templates  
✅ Update CSS/styling  
✅ Create new components  
✅ Add filters and sorting  
✅ Add charts/graphs  
✅ Improve responsive design  
✅ Use Angular features (pipes, directives, etc.)  
✅ Add animations  
✅ Create reusable UI components

### ❌ DON'Ts

❌ Modify `market-feed.service.ts`  
❌ Change WebSocket endpoints  
❌ Modify Kafka topic names  
❌ Change event interfaces  
❌ Remove service injections

---

## 8️⃣ Testing Locally

### Verify Connection

```typescript
// In browser console
// Copy-paste this JavaScript
(() => {
  const ws = new WebSocket("ws://localhost:8085/ws");

  ws.onopen = () => {
    console.log("✅ WebSocket connection successful!");
    ws.close();
  };

  ws.onerror = () => {
    console.log("❌ WebSocket connection failed!");
  };
})();
```

### View Live Events

```bash
# Terminal - watch trades.executed topic
kafka-console-consumer --bootstrap-servers localhost:9092 \
  --topic trades.executed \
  --from-beginning \
  --property print.value=true

# Terminal - watch options.priced topic
kafka-console-consumer --bootstrap-servers localhost:9092 \
  --topic options.priced \
  --from-beginning \
  --property print.value=true
```

---

## 9️⃣ Build & Deploy

### Development Server

```bash
ng serve --open
# Visit: http://localhost:4200
```

### Production Build

```bash
ng build --configuration=production
# Output: dist/trading-ui/
```

### Docker Build (Optional)

```dockerfile
# Dockerfile
FROM node:18 as builder
WORKDIR /app
COPY . .
RUN npm install
RUN ng build --configuration=production

FROM nginx:latest
COPY --from=builder /app/dist/trading-ui /usr/share/nginx/html
EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]
```

---

## 🔟 Quick Troubleshooting

| Problem                    | Solution                                                  |
| -------------------------- | --------------------------------------------------------- |
| "Cannot GET /"             | Run `ng serve` in UI directory                            |
| WebSocket connection fails | Ensure `ws-gateway-service` running on port 8085          |
| No data showing            | Check Kafka broker running on localhost:9092              |
| Events parse error         | Verify event JSON structure matches TypeScript interfaces |
| Blank page                 | Check browser console for errors (F12)                    |
| Slow performance           | Limit trades array to last 100 items                      |

---

## 📝 Project Structure Reminder

```
UI/trading-ui/
├── src/
│   ├── app/
│   │   ├── core/
│   │   │   ├── models/          ← Event interfaces
│   │   │   └── services/        ← market-feed.service.ts (DO NOT MODIFY)
│   │   ├── screens/             ← Components (MODIFY FREELY)
│   │   └── app.component.ts     ← Main app (MODIFY FREELY)
│   └── index.html
├── angular.json                 ← Angular config
└── package.json                 ← Dependencies
```

---

**Happy coding! 🚀**
