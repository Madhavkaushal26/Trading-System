# 🏦 Event-Driven Capital Markets Trading System

A complete, production-ready microservices trading platform with:

- ✅ Java 21 + Spring Boot 3.2.4 backend (7 services)
- ✅ Angular 17 real-time UI
- ✅ Kafka event streaming
- ✅ PostgreSQL persistence
- ✅ Historical order bootstrap (matching engine loads orders on startup)

---

## 📚 Documentation Quick Links

### 🎨 **FOR UI DEVELOPERS** (Angular/Frontend)

Your friend should start here:

1. **[👉 UI_Documentation_Index.md](UI_Documentation_Index.md)** ⭐ **START HERE**
2. [FRIEND_SETUP_GUIDE.md](FRIEND_SETUP_GUIDE.md) - Complete setup in 30 mins
3. [UI_INTEGRATION_GUIDE.md](UI_INTEGRATION_GUIDE.md) - How UI integrates with backend
4. [UI_QUICK_REFERENCE.md](UI_QUICK_REFERENCE.md) - Copy-paste code examples
5. [JSON_PAYLOADS_AND_ARCHITECTURE.md](JSON_PAYLOADS_AND_ARCHITECTURE.md) - Data formats & debugging

### 🔧 **FOR BACKEND DEVELOPERS** (Java/Spring)

Continue with this README below for infrastructure, building, and running services.

---

## ⚙️ Infrastructure Setup

### Architecture

- **Zookeeper**: Service coordination (port 2181)
- **Kafka**: Event streaming broker (port 9092)
- **PostgreSQL 15**: Relational data store (port 5432)
- **Network**: All services on `trading-net` bridge network

### 1. Start the Infrastructure

```bash
docker-compose up -d
```

This will start:

- Zookeeper listening on `localhost:2181`
- Kafka broker listening on `localhost:9092`
- PostgreSQL database on `localhost:5432` with:
  - Database: `trading_system`
  - User: `postgres`
  - Password: `root`

Verify all services are running:

```bash
docker-compose ps
```

### 2. Create Kafka Topics

Once Kafka is running, create the required topics with 3 partitions each and replication factor of 1:

```bash
docker exec kafka kafka-topics --create --bootstrap-server localhost:9092 --topic orders.new --partitions 3 --replication-factor 1
docker exec kafka kafka-topics --create --bootstrap-server localhost:9092 --topic orders.validated --partitions 3 --replication-factor 1
docker exec kafka kafka-topics --create --bootstrap-server localhost:9092 --topic orders.cancel --partitions 3 --replication-factor 1
docker exec kafka kafka-topics --create --bootstrap-server localhost:9092 --topic orders.replace --partitions 3 --replication-factor 1
docker exec kafka kafka-topics --create --bootstrap-server localhost:9092 --topic trades.executed --partitions 3 --replication-factor 1
docker exec kafka kafka-topics --create --bootstrap-server localhost:9092 --topic options.priced --partitions 3 --replication-factor 1
docker exec kafka kafka-topics --create --bootstrap-server localhost:9092 --topic executions.ack --partitions 3 --replication-factor 1
docker exec kafka kafka-topics --create --bootstrap-server localhost:9092 --topic orders.rejected --partitions 3 --replication-factor 1
```

### 3. Verify Topics

List all created topics:

```bash
docker exec kafka kafka-topics --list --bootstrap-server localhost:9092
```

You should see all 8 topics listed.

---

## 🏗️ Building the Project

This is a **multi-module Maven project** with 7 production services. All services inherit from a unified parent POM to ensure consistent versioning.

### ✅ Build All 7 Modules

Build all services and skip tests:

```bash
mvn clean install -DskipTests
```

**Result**:

- All 7 modules compile and package successfully
- Each service produces a 1.0.0 JAR
- Build time: ~18 seconds

**Modules built**:

1. `trading-events-lib-1.0.0.jar` - Shared event models
2. `fix-gateway-service-1.0.0.jar` - FIX protocol adapter (port 9090)
3. `order-service-1.0.0.jar` - Order validation (port 8081)
4. `matching-engine-service-1.0.0.jar` - Order matching **+ historical bootstrap** (port 8082)
5. `execution-service-1.0.0.jar` - Trade persistence (port 8083)
6. `pricing-service-1.0.0.jar` - Option pricing (port 8084)
7. `ws-gateway-service-1.0.0.jar` - WebSocket broadcaster (port 8085)

### Build Specific Modules

```bash
mvn clean install -DskipTests -pl trading-events-lib,order-service -am
```

---

## 🚀 Running Services

### Start Each Service

```bash
# Terminal 1: Matching Engine (with order bootstrap)
cd matching-engine-service
java -jar target/matching-engine-service-1.0.0.jar

# Terminal 2: Order Service
cd order-service
java -jar target/order-service-1.0.0.jar

# Terminal 3: Execution Service
cd execution-service
java -jar target/execution-service-1.0.0.jar

# Terminal 4: Pricing Service
cd pricing-service
java -jar target/pricing-service-1.0.0.jar

# Terminal 5: WebSocket Gateway
cd ws-gateway-service
java -jar target/ws-gateway-service-1.0.0.jar

# Terminal 6: Angular UI
cd UI/trading-ui
npm install  # (first time only)
ng serve --open
```

### Expected Output

When all services are running:

```
✅ Matching Engine: Started MatchingEngineApplication in 11.4s
✅ Order Service: Started OrderServiceApplication in 9.2s
✅ Execution Service: Started ExecutionServiceApplication in 8.5s
✅ Pricing Service: Started PricingServiceApplication in 8.8s
✅ WebSocket Gateway: Started WsGatewayServiceApplication in 9.1s
✅ Angular UI: ng serve is listening on localhost:4200
```

### Verify Connection

1. Open browser: `http://localhost:4200`
2. Open DevTools (F12)
3. Check Console for `[STOMP] CONNECTED` message
4. Check Network tab → WS filter → see WebSocket connection to `localhost:8085/ws`

---

## 🔑 Key Features

### ✅ Backend

- **Real-time Order Matching**: In-memory with price/time priority
- **📊 Historical Order Bootstrap**: Matching engine loads all NEW orders from database on startup
- **Black-Scholes Pricing**: Automatic option pricing after each trade
- **Kafka-based**: Fully event-driven, async architecture
- **PostgreSQL**: Persistent storage for orders and trades
- **WebSocket**: Real-time updates to UI clients

### ✅ Frontend

- **Live Order Blotter**: Real-time trade display
- **Option Pricing Cards**: Dynamic call/put prices
- **Responsive Design**: Desktop and mobile support
- **Auto-reconnect**: WebSocket handles disconnections
- **Catch-up Data**: Receives recent market state on connect

---

## 📊 Service Ports & URLs

| Service           | Port | URL                    | Protocol  |
| ----------------- | ---- | ---------------------- | --------- |
| Kafka             | 9092 | localhost:9092         | PLAINTEXT |
| FIX Gateway       | 9090 | FIX client connection  | FIX/FIXT  |
| Order Service     | 8081 | http://localhost:8081  | HTTP      |
| Matching Engine   | 8082 | http://localhost:8082  | HTTP      |
| Execution Service | 8083 | http://localhost:8083  | HTTP      |
| Pricing Service   | 8084 | http://localhost:8084  | HTTP      |
| WebSocket Gateway | 8085 | ws://localhost:8085/ws | WebSocket |
| Angular UI        | 4200 | http://localhost:4200  | HTTP      |

---

| Topic              | Direction | Producer                    | Consumer                        |
| ------------------ | --------- | --------------------------- | ------------------------------- |
| `orders.new`       | →         | FIX Gateway / Order Service | Order Service → Matching Engine |
| `orders.validated` | →         | Order Service               | Matching Engine                 |
| `orders.cancel`    | →         | FIX Gateway                 | Matching Engine                 |
| `orders.replace`   | →         | FIX Gateway                 | Matching Engine                 |
| `trades.executed`  | →         | Matching Engine             | Execution Service → WebSocket   |
| `options.priced`   | →         | Pricing Service             | WebSocket                       |
| `executions.ack`   | →         | Execution Service           | Order Service (audit)           |
| `orders.rejected`  | →         | Order Service               | FIX Gateway (response)          |

---

## 🔍 Order Bootstrap Feature

**New in this release:** The matching engine now loads historical orders from the database on startup!

### How It Works

1. **Application starts** → Spring context initializes
2. **ApplicationRunner bean executes** → Queries database for all `NEW` status orders
3. **Orders loaded** → Converted to BookOrder objects and added to OrderBook
4. **No re-matching** → Orders are loaded as-is (you must send new orders to trigger matches)
5. **Ready for trading** → Engine is ready to match incoming new orders

### Database Schema

Orders table structure:

```sql
CREATE TABLE orders (
  order_id VARCHAR(255) PRIMARY KEY,
  cl_ord_id VARCHAR(255),
  symbol VARCHAR(10),
  side CHAR(1),           -- '1'=BUY, '2'=SELL
  price DECIMAL(10,2),
  quantity INT,
  cum_qty INT,
  leaves_qty INT,
  status VARCHAR(20),     -- 'NEW', 'FILLED', 'CANCELED', 'REPLACED'
  timestamp TIMESTAMP,
  -- ... other columns
);
```

### Example: Load 10 Historical Orders

1. Create orders in database with `status='NEW'` for symbol `AAPL`, `IBM`, etc.
2. Start matching engine: `java -jar matching-engine-service-1.0.0.jar`
3. Check logs for: `=== BOOTSTRAP COMPLETE: 10 orders loaded into order book ===`
4. Send new orders → they will match against bootstrapped orders

### Code Location

[OrderBootstrapConfig.java](matching-engine-service/src/main/java/com/trading/matching/config/OrderBootstrapConfig.java)

---

## 🧪 Testing the System

### Manual End-to-End Test

1. **Start all services** (see "Running Services" section above)
2. **Open UI** in browser: http://localhost:4200
3. **Create an order** via FIX or API:
   ```bash
   curl -X POST http://localhost:8081/orders \
     -H "Content-Type: application/json" \
     -d '{
       "symbol": "AAPL",
       "side": "BUY",
       "price": 150.50,
       "quantity": 100
     }'
   ```
4. **Watch UI update** with trade execution in real time
5. **Check option prices** for the matched symbol

### Kafka Topic Monitoring

Monitor messages on a specific topic:

```bash
docker exec kafka kafka-console-consumer --bootstrap-server localhost:9092 --topic trades.executed --from-beginning --max-messages 5
```

---

## 📦 Project Structure

```
FInal/
├── pom.xml                              # Root Maven POM with 7 modules
├── docker-compose.yml                   # Zookeeper, Kafka, PostgreSQL
├── README.md                            # This file
├──
├── trading-events-lib/                  # Shared event models
│   └── pom.xml
│
├── fix-gateway-service/                 # FIX protocol adapter
│   ├── pom.xml
│   └── src/main/java/com/trading/fix/...
│
├── order-service/                       # Order validation & persistence
│   ├── pom.xml
│   └── src/main/java/com/trading/order/...
│
├── matching-engine-service/             # Core matching engine + BOOTSTRAP
│   ├── pom.xml
│   ├── src/main/java/com/trading/matching/...
│   ├── src/main/java/com/trading/matching/config/OrderBootstrapConfig.java
│   ├── src/main/java/com/trading/matching/entity/Order.java
│   └── src/main/java/com/trading/matching/repository/OrderRepository.java
│
├── execution-service/                   # Trade persistence
│   ├── pom.xml
│   └── src/main/java/com/trading/execution/...
│
├── pricing-service/                     # Black-Scholes option pricing
│   ├── pom.xml
│   └── src/main/java/com/trading/pricing/...
│
├── ws-gateway-service/                  # WebSocket broadcaster
│   ├── pom.xml
│   └── src/main/java/com/trading/gateway/...
│
├── UI/                                  # Angular 17 frontend
│   └── trading-ui/
│       ├── angular.json
│       ├── package.json
│       ├── src/app/core/services/market-feed.service.ts
│       ├── src/app/components/live-order-blotter/
│       └── src/app/components/options-pricing/
│
├── UI_INTEGRATION_GUIDE.md              # How UI integrates with backend
├── UI_QUICK_REFERENCE.md                # Code examples and patterns
├── JSON_PAYLOADS_AND_ARCHITECTURE.md    # Data formats & debugging
├── FRIEND_SETUP_GUIDE.md                # Setup instructions for UI dev
└── UI_Documentation_Index.md            # Navigation & quick links

```

---

## ⚡ Common Commands

### Development Workflow

```bash
# Clean build
mvn clean

# Build all (skip tests)
mvn install -DskipTests

# Build specific module
mvn install -pl order-service -DskipTests

# Build module + dependencies
mvn install -pl order-service -am -DskipTests

# Run tests (infrastructure must be running)
mvn test

# View dependency tree
mvn dependency:tree

# Find dependency conflicts
mvn dependency:analyze
```

### Docker Management

```bash
# Start all infrastructure
docker-compose up -d

# Stop all
docker-compose down

# View logs
docker-compose logs -f kafka

# Clean everything (remove volumes)
docker-compose down -v

# Rebuild from scratch
docker-compose build --no-cache && docker-compose up -d
```

### Service Management

```bash
# Kill Java processes
pkill java

# Windows - Kill Java processes
Stop-Process -Name java -Force

# Check port usage (Linux/Mac)
lsof -i :8081

# Windows - Check port usage
netstat -ano | findstr :8081

# View matching engine bootstrap logs
java -jar matching-engine-service/target/matching-engine-service-1.0.0.jar | grep BOOTSTRAP
```

---

## 🐛 Troubleshooting

### Infrastructure Issues

| Issue                        | Solution                                                                        |
| ---------------------------- | ------------------------------------------------------------------------------- |
| `docker-compose up` fails    | Run `docker-compose down -v` first to clean volumes, then try again             |
| Kafka topics not created     | Verify Kafka is running: `docker-compose ps` \| Topic command needs Kafka ready |
| PostgreSQL connection failed | Check password in application.properties: should be `root` not `postgres`       |

### Build Issues

| Issue                      | Solution                                                        |
| -------------------------- | --------------------------------------------------------------- |
| "Cannot find symbol Order" | Run `mvn clean install` to rebuild trading-events-lib first     |
| JAR file is locked         | Kill Java processes: `Stop-Process -Name java -Force` (Windows) |
| Build hangs                | Use `Ctrl+C` to interrupt, then retry with `-q` for quiet mode  |

### Runtime Issues

| Issue                        | Solution                                                                    |
| ---------------------------- | --------------------------------------------------------------------------- |
| "No bootstrap orders loaded" | Verify database has orders with `status='NEW'` \| Check logs for SQL errors |
| WebSocket connection fails   | Verify ws-gateway-service is running on port 8085                           |
| Trades not displaying in UI  | Check browser DevTools → Network → WS filter → verify messages flowing      |
| Option prices show NaN       | Verify pricing-service is running and receiving trade.executed events       |

---

## 📖 For UI Developers: Transition Guide

If you're handing off the UI to a colleague:

1. **Give them these files** (entire folder + docs):
   - `UI/trading-ui/` (complete Angular project)
   - [FRIEND_SETUP_GUIDE.md](FRIEND_SETUP_GUIDE.md) - Start here! ⭐
   - [UI_INTEGRATION_GUIDE.md](UI_INTEGRATION_GUIDE.md) - Architecture reference
   - [UI_QUICK_REFERENCE.md](UI_QUICK_REFERENCE.md) - Code examples
   - [JSON_PAYLOADS_AND_ARCHITECTURE.md](JSON_PAYLOADS_AND_ARCHITECTURE.md) - Data debugging

2. **Key constraints they MUST follow**:
   - ✅ They CAN modify: styling, layout, components, charts, dark mode, etc.
   - ❌ They CANNOT modify: WebSocket endpoints, Kafka topic names, event model structure
   - ✅ They CAN add: columns to order blotter, new pricing widgets, etc.
   - ❌ They CANNOT change: MarketFeedService connection logic or STOMP subscriptions

3. **Setup time**: ~30 minutes from scratch

4. **First task**: Run [FRIEND_SETUP_GUIDE.md](FRIEND_SETUP_GUIDE.md) from start to finish

---

## 📞 Support Resources

- **Architecture Decisions**: See [JSON_PAYLOADS_AND_ARCHITECTURE.md](JSON_PAYLOADS_AND_ARCHITECTURE.md) for system design
- **Integration Details**: See [UI_INTEGRATION_GUIDE.md](UI_INTEGRATION_GUIDE.md) for backend integration points
- **Code Examples**: See [UI_QUICK_REFERENCE.md](UI_QUICK_REFERENCE.md) for TypeScript/HTML patterns
- **Setup Issues**: See [FRIEND_SETUP_GUIDE.md](FRIEND_SETUP_GUIDE.md) troubleshooting section
- **Navigation**: Use [UI_Documentation_Index.md](UI_Documentation_Index.md) to find what you need

---

## 🎯 Next Steps

- [ ] Run `docker-compose up -d` to start infrastructure
- [ ] Run `mvn clean install -DskipTests` to build all services
- [ ] Start each service in separate terminals
- [ ] Open http://localhost:4200 in browser
- [ ] Create a test order and watch it match in real-time
- [ ] Share documentation with UI developer via FRIEND_SETUP_GUIDE.md

---

**Happy trading! 🚀**
mvn clean install -pl order-service -am

````

**Build only packaging (no tests)**:

```bash
mvn clean package -DskipTests
````

### Multi-Module Structure

```
pom.xml (root - trading-platform 1.0.0)
├── Parent: Spring Boot 3.2.4
├── Java: 17
├── Dependency Management: trading-events-lib BOM
├── Plugin Management: maven-compiler-plugin 3.11.0
└── Modules (8 total, 7 included):
    ├── trading-events-lib (plain jar)
    ├── fix-gateway-service (Spring Boot app)
    ├── order-service (Spring Boot app)
    ├── matching-engine-service (Spring Boot app)
    ├── execution-service (Spring Boot app)
    ├── pricing-service (Spring Boot app)
    ├── ws-gateway-service (Spring Boot app)
    └── integration-tests (temporarily disabled)
```

### Quick Start Commands

```bash
# Full rebuild
cd c:\Users\madha\Downloads\CMT Lab\FInal
mvn clean install -DskipTests

# View all compiled modules
Get-ChildItem C:\Users\madha\.m2\repository\com\trading\ -Recurse -Filter "*.jar"

# Check parent version
mvn help:active-profiles

# Verify multimodule dependency tree
mvn dependency:tree
```

### ### 4. Verify PostgreSQL Setup

Connect to the database to verify initialization:

```bash
docker exec -it postgres psql -U trader -d trading_system -c "\dt"
```

This displays all tables created by `init.sql`:

- `orders`
- `executions`
- `security_master`
- `customer_master`

Verify seed data:

```bash
docker exec -it postgres psql -U trader -d trading_system -c "SELECT * FROM security_master;"
docker exec -it postgres psql -U trader -d trading_system -c "SELECT * FROM customer_master;"
```

## Database Schema

### orders

- `order_id` (VARCHAR, PK): Unique order identifier
- `cl_ord_id` (VARCHAR): Client order identifier
- `symbol` (VARCHAR(20)): Trading symbol
- `side` (CHAR(1)): Buy/Sell indicator
- `price` (NUMERIC(15,2)): Order price
- `quantity` (NUMERIC(15,0)): Order quantity
- `status` (VARCHAR(20)): Order status
- `created_at` (TIMESTAMPTZ): Timestamp

### executions

- `exec_id` (VARCHAR, PK): Unique execution identifier
- `order_id` (VARCHAR, FK): Foreign key to orders
- `symbol` (VARCHAR(20)): Trading symbol
- `side` (CHAR(1)): Buy/Sell indicator
- `exec_qty` (NUMERIC): Executed quantity
- `exec_price` (NUMERIC(15,2)): Execution price
- `matched_at` (TIMESTAMPTZ): Execution timestamp

### security_master

- `symbol` (VARCHAR(20), PK): Trading symbol
- `description` (VARCHAR(100)): Security description
- `lot_size` (INT): Trading lot size

### customer_master

- `customer_code` (VARCHAR(20), PK): Unique customer code
- `customer_name` (VARCHAR(100)): Customer name
- `customer_type` (VARCHAR(20)): RETAIL or INSTITUTIONAL
- `credit_limit` (NUMERIC(20,2)): Credit limit

## Seed Data

**Securities**: GOOG, MSFT, IBM, AAPL, AMZN

**Customers**:

- `CLIENT_A`: Retail Investment LLC (RETAIL tier, $500k credit)
- `CLIENT_B`: Institutional Capital Partners (INSTITUTIONAL tier, $50M credit)

## Kafka Topics

| Topic            | Partitions | Replication Factor | Purpose                |
| ---------------- | ---------- | ------------------ | ---------------------- |
| orders.new       | 3          | 1                  | New order events       |
| orders.validated | 3          | 1                  | Validated order events |
| trades.executed  | 3          | 1                  | Trade execution events |
| options.priced   | 3          | 1                  | Option pricing events  |

## Maintenance

### Stop All Services

```bash
docker-compose down
```

### Stop Services with Volume Cleanup

```bash
docker-compose down -v
```

### View Logs

```bash
# All services
docker-compose logs -f

# Specific service
docker-compose logs -f kafka
docker-compose logs -f postgres
docker-compose logs -f zookeeper
```

### Access PostgreSQL CLI

```bash
docker exec -it postgres psql -U trader -d trading_system
```

### Produce Test Messages to Kafka

```bash
docker exec -it kafka bash -c 'echo "test message" | kafka-console-producer --broker-list localhost:9092 --topic orders.new'
```

### Consume Messages from Kafka Topic

```bash
docker exec kafka kafka-console-consumer --bootstrap-server localhost:9092 --topic orders.new --from-beginning
```

## Troubleshooting

### Ports Already in Use

If ports 2181, 9092, or 5432 are already in use, modify the port mappings in `docker-compose.yml` before starting.

### Kafka Connection Issues

Ensure Zookeeper has fully started before Kafka broker attempts to connect. The docker-compose.yml includes proper `depends_on` configuration.

### Database Connection Issues

PostgreSQL includes a healthcheck. For Spring Boot applications, use:

- Host: `localhost` or service name `postgres` (if on same network)
- Port: `5432`
- Database: `trading_system`
- User: `trader`
- Password: `trader123`

## Next Steps

Once infrastructure is running:

1. Develop Spring Boot microservices to consume/produce from Kafka topics
2. Build order management service to persist to PostgreSQL
3. Implement trade matching engine
4. Add option pricing service
