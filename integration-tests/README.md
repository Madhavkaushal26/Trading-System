# Trading System Integration Tests

End-to-end integration test suite for the event-driven trading system.

## Prerequisites

1. **Docker & Docker Compose** - Required for running services
2. **Java 17+** - Required to run tests
3. **Maven 3.8+** - Required to build tests

## Setup

### Start Infrastructure

```bash
# Start Kafka and PostgreSQL
docker-compose up -d

# Wait ~10 seconds for services to be ready
sleep 10
```

### Start Microservices (in this order)

Terminal 1 - FIX Gateway:

```bash
cd fix-gateway-service
java -jar target/fix-gateway-service-1.0.0.jar
```

Terminal 2 - Order Service:

```bash
cd order-service
java -jar target/order-service-1.0.0.jar
```

Terminal 3 - Matching Engine:

```bash
cd matching-engine-service
java -jar target/matching-engine-service-1.0.0.jar
```

Terminal 4 - Execution Service:

```bash
cd execution-service
java -jar target/execution-service-1.0.0.jar
```

Terminal 5 - Pricing Service:

```bash
cd pricing-service
java -jar target/pricing-service-1.0.0.jar
```

Terminal 6 - WebSocket Gateway:

```bash
cd ws-gateway-service
java -jar target/ws-gateway-service-1.0.0.jar
```

### Run Tests

From the `integration-tests` directory:

```bash
mvn clean test -Dtest=IntegrationSmokeTest
```

To run a specific test:

```bash
mvn test -Dtest=IntegrationSmokeTest#testNewLimitOrderAck
```

## Test Suite

### Test 1: `testNewLimitOrderAck`

- Sends BUY AAPL 100 @ 150.00 as a limit order
- Verifies execution ack with NEW status
- Confirms order appears in database

### Test 2: `testFullMatchProducesTrade`

- Sends BUY MSFT 100 @ 200.00 (resting)
- Sends matching SELL MSFT 100 @ 200.00
- Verifies:
  - Trade appears on `trades.executed` topic
  - Both sides get FILL execution reports (execType=2)
  - Execution records persisted
  - Option prices generated

### Test 3: `testPartialFill`

- Sends SELL AAPL 500 @ 180.00 (resting)
- Sends BUY AAPL 200 @ 180.00 (partial match)
- Verifies:
  - Buy side: FILL (execType=2, leaves=0, cum=200)
  - Sell side: PARTIAL (execType=1, leaves=300, cum=200)

### Test 4: `testInvalidSymbolRejected`

- Sends BUY FAKECORP 50 @ 10.00 (invalid symbol)
- Verifies rejection (execType=8)
- Confirms no order in database

### Test 5: `testCancelRestingOrder`

- Sends BUY IBM 100 @ 90.00
- Sends cancel request
- Verifies CANCELED execution (execType=4, leaves=0)
- Confirms order status = CANCELED

### Test 6: `testCancelFilledOrderReject`

- Sends matching BUY/SELL orders for AAPL
- Waits for both fills
- Attempts to cancel the filled buy order
- Verifies rejection (execType=8)

### Test 7: `testReplaceOrderPrice`

- Sends BUY AAPL 100 @ 95.00
- Sends replace request to change price to 100.00
- Verifies REPLACED execution (execType=5)

### Test 8: `testMarketOrderNoLiquidity`

- Sends BUY AAPL 50 as market order (no liquidity)
- Verifies:
  - Order accepted (execType=0)
  - No execution occurs
  - Order can be canceled
  - No trade generated

## Architecture

The integration tests use:

- **FIX Protocol**: Send orders via FIX Initiator to the FIX Gateway (port 9876)
- **Kafka**: Consume events from topics:
  - `trades.executed` - TradeEvent
  - `executions.ack` - ExecutionReportEvent
  - `options.priced` - OptionPriceEvent
- **PostgreSQL**: Verify order and execution persistence
- **Awaitility**: Async waiting for event arrival with timeouts

Each test:

1. Creates a new Kafka consumer with unique group ID (for fresh offset)
2. Sends orders via FIX
3. Waits for events asynchronously (max 5-10 seconds)
4. Verifies state in Kafka and/or database
5. Cleans up resting orders via cancel requests

## Troubleshooting

### Connection Refused

- Ensure all services are running in order
- Check that localhost:9876, 8081-8084, 9092, 5432 are accessible

### Timeout Waiting for Event

- Check Kafka broker is running: `docker ps | grep kafka`
- Check service logs for errors
- Verify topics exist: `kafka-topics.sh --bootstrap-server localhost:9092 --list`

### Database Errors

- Verify PostgreSQL is running: `docker ps | grep postgres`
- Check database connection: `psql -h localhost -U trader -d trading_system`

### FIX Connection Issues

- Check FIX Gateway logs for bind/listen errors
- Verify no other service is using port 9876

## Notes

- Tests run sequentially to maintain clean order book state
- Each test includes cleanup (cancel remaining orders)
- Timeouts are generous (5-10s) for slow machines
- Tests log their progress to stdout
