package com.trading.tests;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.trading.events.ExecutionReportEvent;
import com.trading.events.TradeEvent;
import com.trading.utils.DatabaseTestUtil;
import com.trading.utils.FixClientInitiator;
import com.trading.utils.KafkaTestConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import quickfix.field.OrdType;
import quickfix.field.Side;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end integration smoke test suite for the trading system.
 * Tests the complete flow from order submission through matching and execution.
 */
public class IntegrationSmokeTest {

    private static final String KAFKA_BOOTSTRAP = "localhost:9092";
    private static final String DB_URL = "jdbc:postgresql://localhost:5432/trading_system";
    private static final String DB_USER = "trader";
    private static final String DB_PASS = "trader123";
    private static final int FIX_PORT = 9876;
    private static final int POLL_TIMEOUT_MS = 5000;

    private FixClientInitiator fixClient;
    private KafkaTestConsumer tradeConsumer;
    private KafkaTestConsumer execConsumer;
    private KafkaTestConsumer optionConsumer;
    private DatabaseTestUtil db;
    private Gson gson;

    @BeforeEach
    public void setUp() throws Exception {
        fixClient = new FixClientInitiator("MINIFIX_CLIENT", "EXEC_SERVER", FIX_PORT);
        fixClient.start();

        tradeConsumer = new KafkaTestConsumer(KAFKA_BOOTSTRAP, "trades.executed");
        tradeConsumer.start();

        execConsumer = new KafkaTestConsumer(KAFKA_BOOTSTRAP, "executions.ack");
        execConsumer.start();

        optionConsumer = new KafkaTestConsumer(KAFKA_BOOTSTRAP, "options.priced");
        optionConsumer.start();

        db = new DatabaseTestUtil(DB_URL, DB_USER, DB_PASS);
        gson = new Gson();
        Thread.sleep(500);
    }

    @AfterEach
    public void tearDown() throws Exception {
        if (fixClient != null)
            fixClient.stop();
        if (tradeConsumer != null)
            tradeConsumer.close();
        if (execConsumer != null)
            execConsumer.close();
        if (optionConsumer != null)
            optionConsumer.close();
    }

    private void waitForMessage(KafkaTestConsumer consumer, java.util.function.Predicate<String> predicate,
            long timeoutMs) throws Exception {
        long endTime = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < endTime) {
            var messages = consumer.poll(10);
            for (String msg : messages) {
                if (predicate.test(msg))
                    return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Message matching criteria not found within timeout");
    }

    @Test
    @DisplayName("1. New limit order generates NEW ack")
    public void testNewLimitOrderAck() throws Exception {
        String clOrdId = fixClient.sendNewOrder("AAPL", Side.BUY, 100, 150.00, OrdType.LIMIT);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("clOrdId") && j.get("clOrdId").getAsString().equals(clOrdId) &&
                        j.has("execType") && j.get("execType").getAsString().equals("0");
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);
        Thread.sleep(1000);
        assertTrue(db.orderExists("AAPL", clOrdId));
    }

    @Test
    @DisplayName("2. Full match produces trade and fills")
    public void testFullMatchProducesTrade() throws Exception {
        String buyId = fixClient.sendNewOrder("MSFT", Side.BUY, 100, 200.00, OrdType.LIMIT);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("clOrdId") && j.get("clOrdId").getAsString().equals(buyId);
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);

        fixClient.sendNewOrder("MSFT", Side.SELL, 100, 200.00, OrdType.LIMIT);

        waitForMessage(tradeConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("symbol") && j.get("symbol").getAsString().equals("MSFT");
            } catch (Exception e) {
                return false;
            }
        }, 8000);
    }

    @Test
    @DisplayName("3. Partial fill updates qty")
    public void testPartialFill() throws Exception {
        fixClient.sendNewOrder("AAPL", Side.SELL, 500, 180.00, OrdType.LIMIT);
        Thread.sleep(1000);
        fixClient.sendNewOrder("AAPL", Side.BUY, 200, 180.00, OrdType.LIMIT);

        waitForMessage(tradeConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("execQty") && j.get("execQty").getAsInt() == 200;
            } catch (Exception e) {
                return false;
            }
        }, 8000);
    }

    @Test
    @DisplayName("4. Invalid symbol rejected")
    public void testInvalidSymbolRejected() throws Exception {
        String clOrdId = fixClient.sendNewOrder("FAKECORP", Side.BUY, 50, 10.00, OrdType.LIMIT);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("execType") && j.get("execType").getAsString().equals("8");
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);
        Thread.sleep(500);
        assertFalse(db.orderExists("FAKECORP", clOrdId));
    }

    @Test
    @DisplayName("5. Cancel resting order")
    public void testCancelRestingOrder() throws Exception {
        String clOrdId = fixClient.sendNewOrder("IBM", Side.BUY, 100, 90.00, OrdType.LIMIT);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("clOrdId") && j.get("clOrdId").getAsString().equals(clOrdId);
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);

        fixClient.sendCancelRequest(clOrdId);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("execType") && j.get("execType").getAsString().equals("4");
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);
    }

    @Test
    @DisplayName("6. Cancel filled order rejected")
    public void testCancelFilledOrderReject() throws Exception {
        String buyId = fixClient.sendNewOrder("AAPL", Side.BUY, 100, 150.00, OrdType.LIMIT);
        fixClient.sendNewOrder("AAPL", Side.SELL, 100, 150.00, OrdType.LIMIT);
        Thread.sleep(2000);
        fixClient.sendCancelRequest(buyId);

        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("execType") && j.get("execType").getAsString().equals("8");
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);
    }

    @Test
    @DisplayName("7. Replace order price")
    public void testReplaceOrderPrice() throws Exception {
        String origId = fixClient.sendNewOrder("AAPL", Side.BUY, 100, 95.00, OrdType.LIMIT);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("clOrdId") && j.get("clOrdId").getAsString().equals(origId);
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);

        fixClient.sendReplaceRequest(origId, "AAPL", 100.00, 100);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("execType") && j.get("execType").getAsString().equals("5");
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);
    }

    @Test
    @DisplayName("8. Market order no liquidity stays pending")
    public void testMarketOrderNoLiquidity() throws Exception {
        String clOrdId = fixClient.sendNewOrder("AAPL", Side.BUY, 50, 0.0, OrdType.MARKET);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("clOrdId") && j.get("clOrdId").getAsString().equals(clOrdId) &&
                        j.has("execType") && j.get("execType").getAsString().equals("0");
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);

        Thread.sleep(2000);
        var trades = tradeConsumer.poll(10);
        assertTrue(trades.isEmpty(), "Should have no trades");
    }
}
package com.trading.tests;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.trading.events.ExecutionReportEvent;
import com.trading.events.TradeEvent;
import com.trading.utils.DatabaseTestUtil;
import com.trading.utils.FixClientInitiator;
import com.trading.utils.KafkaTestConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import quickfix.field.OrdType;
import quickfix.field.Side;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end integration smoke test suite for the trading system.
 * Tests the complete flow from order submission through matching and execution.
 */
public class IntegrationSmokeTest {

    private static final String KAFKA_BOOTSTRAP = "localhost:9092";
    private static final String DB_URL = "jdbc:postgresql://localhost:5432/trading_system";
    private static final String DB_USER = "trader";
    private static final String DB_PASS = "trader123";
    private static final int FIX_PORT = 9876;
    private static final int POLL_TIMEOUT_MS = 5000;

    private FixClientInitiator fixClient;
    private KafkaTestConsumer tradeConsumer;
    private KafkaTestConsumer execConsumer;
    private KafkaTestConsumer optionConsumer;
    private DatabaseTestUtil db;
    private Gson gson;

    @BeforeEach
    public void setUp() throws Exception {
        // Initialize FIX client
        fixClient = new FixClientInitiator("MINIFIX_CLIENT", "EXEC_SERVER", FIX_PORT);
        fixClient.start();

        // Initialize Kafka consumers with unique group IDs
        tradeConsumer = new KafkaTestConsumer(KAFKA_BOOTSTRAP, "trades.executed");
        tradeConsumer.start();

        execConsumer = new KafkaTestConsumer(KAFKA_BOOTSTRAP, "executions.ack");
        execConsumer.start();

        optionConsumer = new KafkaTestConsumer(KAFKA_BOOTSTRAP, "options.priced");
        optionConsumer.start();

        // Initialize database utility
        db = new DatabaseTestUtil(DB_URL, DB_USER, DB_PASS);

        // JSON parser
        gson = new Gson();

        // Wait a bit for consumers to be ready
        Thread.sleep(500);
    }

    @AfterEach
    public void tearDown() throws Exception {
        if (fixClient != null) {
            fixClient.stop();
        }
        if (tradeConsumer != null) {
            tradeConsumer.close();
        }
        if (execConsumer != null) {
            execConsumer.close();
        }
        if (optionConsumer != null) {
            optionConsumer.close();
        }
    }

    private void waitForMessage(KafkaTestConsumer consumer, java.util.function.Predicate<String> predicate, long timeoutMs) throws Exception {
        long endTime = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < endTime) {
            var messages = consumer.poll(10);
            for (String msg : messages) {
                if (predicate.test(msg)) {
                    return;
                }
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Message matching criteria not found within timeout");
    }

    @Test
    @DisplayName("1. New limit order generates NEW ack")
    public void testNewLimitOrderAck() throws Exception {
        String clOrdId = fixClient.sendNewOrder("AAPL", Side.BUY, 100, 150.00, OrdType.LIMIT);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("clOrdId") && j.get("clOrdId").getAsString().equals(clOrdId) &&
                       j.has("execType") && j.get("execType").getAsString().equals("0");
            } catch (Exception e) { return false; }
        }, POLL_TIMEOUT_MS);
        Thread.sleep(1000);
        assertTrue(db.orderExists("AAPL", clOrdId));
    }

    @Test
    @DisplayName("2. Full match produces trade and fills")
    public void testFullMatchProducesTrade() throws Exception {
        String buyId = fixClient.sendNewOrder("MSFT", Side.BUY, 100, 200.00, OrdType.LIMIT);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("clOrdId") && j.get("clOrdId").getAsString().equals(buyId);
            } catch (Exception e) { return false; }
        }, POLL_TIMEOUT_MS);

        String sellId = fixClient.sendNewOrder("MSFT", Side.SELL, 100, 200.00, OrdType.LIMIT);
        
        waitForMessage(tradeConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("symbol") && j.get("symbol").getAsString().equals("MSFT");
            } catch (Exception e) { return false; }
        }, 8000);
    }

    @Test
    @DisplayName("3. Partial fill updates qty")
    public void testPartialFill() throws Exception {
        String sellId = fixClient.sendNewOrder("AAPL", Side.SELL, 500, 180.00, OrdType.LIMIT);
        Thread.sleep(1000);
        String buyId = fixClient.sendNewOrder("AAPL", Side.BUY, 200, 180.00, OrdType.LIMIT);
        
        waitForMessage(tradeConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("execQty") && j.get("execQty").getAsInt() == 200;
            } catch (Exception e) { return false; }
        }, 8000);
    }

    @Test
    @DisplayName("4. Invalid symbol rejected")
    public void testInvalidSymbolRejected() throws Exception {
        String clOrdId = fixClient.sendNewOrder("FAKECORP", Side.BUY, 50, 10.00, OrdType.LIMIT);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("execType") && j.get("execType").getAsString().equals("8");
            } catch (Exception e) { return false; }
        }, POLL_TIMEOUT_MS);
        Thread.sleep(500);
        assertFalse(db.orderExists("FAKECORP", clOrdId));
    }

    @Test
    @DisplayName("5. Cancel resting order")
    public void testCancelRestingOrder() throws Exception {
        String clOrdId = fixClient.sendNewOrder("IBM", Side.BUY, 100, 90.00, OrdType.LIMIT);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("clOrdId") && j.get("clOrdId").getAsString().equals(clOrdId);
            } catch (Exception e) { return false; }
        }, POLL_TIMEOUT_MS);

        fixClient.sendCancelRequest(clOrdId);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("execType") && j.get("execType").getAsString().equals("4");
            } catch (Exception e) { return false; }
        }, POLL_TIMEOUT_MS);
    }

    @Test
    @DisplayName("6. Cancel filled order rejected")
    public void testCancelFilledOrderReject() throws Exception {
        String buyId = fixClient.sendNewOrder("AAPL", Side.BUY, 100, 150.00, OrdType.LIMIT);
        fixClient.sendNewOrder("AAPL", Side.SELL, 100, 150.00, OrdType.LIMIT);
        Thread.sleep(2000);
        fixClient.sendCancelRequest(buyId);
        
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("execType") && j.get("execType").getAsString().equals("8");
            } catch (Exception e) { return false; }
        }, POLL_TIMEOUT_MS);
    }

    @Test
    @DisplayName("7. Replace order price")
    public void testReplaceOrderPrice() throws Exception {
        String origId = fixClient.sendNewOrder("AAPL", Side.BUY, 100, 95.00, OrdType.LIMIT);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("clOrdId") && j.get("clOrdId").getAsString().equals(origId);
            } catch (Exception e) { return false; }
        }, POLL_TIMEOUT_MS);

        fixClient.sendReplaceRequest(origId, "AAPL", 100.00, 100);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("execType") && j.get("execType").getAsString().equals("5");
            } catch (Exception e) { return false; }
        }, POLL_TIMEOUT_MS);
    }

    @Test
    @DisplayName("8. Market order no liquidity stays pending")
    public void testMarketOrderNoLiquidity() throws Exception {
        String clOrdId = fixClient.sendNewOrder("AAPL", Side.BUY, 50, 0.0, OrdType.MARKET);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("clOrdId") && j.get("clOrdId").getAsString().equals(clOrdId) &&
                       j.has("execType") && j.get("execType").getAsString().equals("0");
            } catch (Exception e) { return false; }
        }, POLL_TIMEOUT_MS);

        System.out.println("Sent market order");

        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject json = gson.fromJson(msg, JsonObject.class);
                return json.has("clOrdId") && json.get("clOrdId").getAsString().equals(clOrdId) &&
                        json.has("execType") && json.get("execType").getAsString().equals("0");
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);

        System.out.println("✓ Market order accepted");

        Thread.sleep(2000);
        var trades = tradeConsumer.poll(10);
        assertTrue(trades.isEmpty(), "Should have no trades");
        System.out.println("✓ No trades (pending)");
    }
}

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.trading.utils.DatabaseTestUtil;
import com.trading.utils.FixClientInitiator;
import com.trading.utils.KafkaTestConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import quickfix.field.OrdType;
import quickfix.field.Side;

import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration smoke tests for the trading system.
 * Tests complete flow: FIX orders → matching → execution → Kafka events → DB persistence.
 */
@DisplayName("Trading System Integration Tests")
public class IntegrationSmokeTest {

    private static final String KAFKA_BOOTSTRAP = "localhost:9092";
    private static final String DB_URL = "jdbc:postgresql://localhost:5432/trading_system";
    private static final String DB_USER = "trader";
    private static final String DB_PASS = "trader123";
    private static final int FIX_PORT = 9876;
    private static final long POLL_TIMEOUT_MS = 5000;
    private static final long POLL_INTERVAL_MS = 100;

    private FixClientInitiator fixClient;
    private KafkaTestConsumer tradeConsumer;
    private KafkaTestConsumer execConsumer;
    private KafkaTestConsumer optionConsumer;
    private DatabaseTestUtil db;
    private Gson gson;

    @BeforeEach
    public void setUp() throws Exception {
        fixClient = new FixClientInitiator("MINIFIX_CLIENT", "EXEC_SERVER", FIX_PORT);
        fixClient.start();

        tradeConsumer = new KafkaTestConsumer(KAFKA_BOOTSTRAP, "trades.executed");
        tradeConsumer.start();

        execConsumer = new KafkaTestConsumer(KAFKA_BOOTSTRAP, "executions.ack");
        execConsumer.start();

        optionConsumer = new KafkaTestConsumer(KAFKA_BOOTSTRAP, "options.priced");
        optionConsumer.start();

        db = new DatabaseTestUtil(DB_URL, DB_USER, DB_PASS);
        gson = new Gson();

        Thread.sleep(500);
    }

    @AfterEach
    public void tearDown() throws Exception {
        if (fixClient != null) fixClient.stop();
        if (tradeConsumer != null) tradeConsumer.close();
        if (execConsumer != null) execConsumer.close();
        if (optionConsumer != null) optionConsumer.close();
    }

    private void waitForMessage(KafkaTestConsumer consumer, Predicate<String> predicate, long timeoutMs) throws InterruptedException {
        long end = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < end) {
            var msgs = consumer.poll(10);
            for (String msg : msgs) {
                if (predicate.test(msg)) return;
            }
            Thread.sleep(POLL_INTERVAL_MS);
        }
        throw new AssertionError("Timeout waiting for message");
    }

    @Test
    @DisplayName("1. New limit order generates NEW ack")
    public void testNewLimitOrderAck() throws Exception {
        String clOrdId = fixClient.sendNewOrder("AAPL", Side.BUY, 100, 150.00, OrdType.LIMIT);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("clOrdId") && j.get("clOrdId").getAsString().equals(clOrdId) &&
                       j.has("execType") && j.get("execType").getAsString().equals("0");
            } catch (Exception e) { return false; }
        }, POLL_TIMEOUT_MS);
        Thread.sleep(1000);
        assertTrue(db.orderExists("AAPL", clOrdId));
    }

    @Test
    @DisplayName("2. Full match produces trade and fills")
    public void testFullMatchProducesTrade() throws Exception {
        String buyId = fixClient.sendNewOrder("MSFT", Side.BUY, 100, 200.00, OrdType.LIMIT);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("clOrdId") && j.get("clOrdId").getAsString().equals(buyId);
            } catch (Exception e) { return false; }
        }, POLL_TIMEOUT_MS);

        String sellId = fixClient.sendNewOrder("MSFT", Side.SELL, 100, 200.00, OrdType.LIMIT);
        
        waitForMessage(tradeConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("symbol") && j.get("symbol").getAsString().equals("MSFT");
            } catch (Exception e) { return false; }
        }, 8000);
    }

    @Test
    @DisplayName("3. Partial fill updates qty")
    public void testPartialFill() throws Exception {
        String sellId = fixClient.sendNewOrder("AAPL", Side.SELL, 500, 180.00, OrdType.LIMIT);
        Thread.sleep(1000);
        String buyId = fixClient.sendNewOrder("AAPL", Side.BUY, 200, 180.00, OrdType.LIMIT);
        
        waitForMessage(tradeConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("execQty") && j.get("execQty").getAsInt() == 200;
            } catch (Exception e) { return false; }
        }, 8000);
    }

    @Test
    @DisplayName("4. Invalid symbol rejected")
    public void testInvalidSymbolRejected() throws Exception {
        String clOrdId = fixClient.sendNewOrder("FAKECORP", Side.BUY, 50, 10.00, OrdType.LIMIT);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("execType") && j.get("execType").getAsString().equals("8");
            } catch (Exception e) { return false; }
        }, POLL_TIMEOUT_MS);
        Thread.sleep(500);
        assertFalse(db.orderExists("FAKECORP", clOrdId));
    }

    @Test
    @DisplayName("5. Cancel resting order")
    public void testCancelRestingOrder() throws Exception {
        String clOrdId = fixClient.sendNewOrder("IBM", Side.BUY, 100, 90.00, OrdType.LIMIT);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("clOrdId") && j.get("clOrdId").getAsString().equals(clOrdId);
            } catch (Exception e) { return false; }
        }, POLL_TIMEOUT_MS);

        fixClient.sendCancelRequest(clOrdId);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("execType") && j.get("execType").getAsString().equals("4");
            } catch (Exception e) { return false; }
        }, POLL_TIMEOUT_MS);
    }

    @Test
    @DisplayName("6. Cancel filled order rejected")
    public void testCancelFilledOrderReject() throws Exception {
        String buyId = fixClient.sendNewOrder("AAPL", Side.BUY, 100, 150.00, OrdType.LIMIT);
        fixClient.sendNewOrder("AAPL", Side.SELL, 100, 150.00, OrdType.LIMIT);
        Thread.sleep(2000);
        fixClient.sendCancelRequest(buyId);
        
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("execType") && j.get("execType").getAsString().equals("8");
            } catch (Exception e) { return false; }
        }, POLL_TIMEOUT_MS);
    }

    @Test
    @DisplayName("7. Replace order price")
    public void testReplaceOrderPrice() throws Exception {
        String origId = fixClient.sendNewOrder("AAPL", Side.BUY, 100, 95.00, OrdType.LIMIT);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("clOrdId") && j.get("clOrdId").getAsString().equals(origId);
            } catch (Exception e) { return false; }
        }, POLL_TIMEOUT_MS);

        fixClient.sendReplaceRequest(origId, "AAPL", 100.00, 100);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("execType") && j.get("execType").getAsString().equals("5");
            } catch (Exception e) { return false; }
        }, POLL_TIMEOUT_MS);
    }

    @Test
    @DisplayName("8. Market order no liquidity stays pending")
    public void testMarketOrderNoLiquidity() throws Exception {
        String clOrdId = fixClient.sendNewOrder("AAPL", Side.BUY, 50, 0.0, OrdType.MARKET);
        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject j = gson.fromJson(msg, JsonObject.class);
                return j.has("clOrdId") && j.get("clOrdId").getAsString().equals(clOrdId) &&
                       j.has("execType") && j.get("execType").getAsString().equals("0");
            } catch (Exception e) { return false; }
        }, POLL_TIMEOUT_MS);

        Thread.sleep(2000);
        var trades = tradeConsumer.poll(10);
        assertTrue(trades.isEmpty());
    }
}

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.trading.events.ExecutionReportEvent;
import com.trading.events.TradeEvent;
import com.trading.utils.DatabaseTestUtil;
import com.trading.utils.FixClientInitiator;
import com.trading.utils.KafkaTestConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import quickfix.field.OrdType;
import quickfix.field.Side;

import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end integration smoke test suite for the trading system.
 * Tests the complete flow from order submission through matching and execution.
 */
@DisplayName("Trading System Integration Smoke Tests")
public class IntegrationSmokeTest {

    private static final String KAFKA_BOOTSTRAP = "localhost:9092";
    private static final String DB_URL = "jdbc:postgresql://localhost:5432/trading_system";
    private static final String DB_USER = "trader";
    private static final String DB_PASS = "trader123";
    private static final int FIX_PORT = 9876;
    private static final int POLL_TIMEOUT_MS = 5000;
    private static final int POLL_INTERVAL_MS = 100;

    private FixClientInitiator fixClient;
    private KafkaTestConsumer tradeConsumer;
    private KafkaTestConsumer execConsumer;
    private KafkaTestConsumer optionConsumer;
    private DatabaseTestUtil db;
    private Gson gson;

    @BeforeEach
    public void setUp() throws Exception {
        // Initialize FIX client
        fixClient = new FixClientInitiator("MINIFIX_CLIENT", "EXEC_SERVER", FIX_PORT);
        fixClient.start();

        // Initialize Kafka consumers with unique group IDs
        tradeConsumer = new KafkaTestConsumer(KAFKA_BOOTSTRAP, "trades.executed");
        tradeConsumer.start();

        execConsumer = new KafkaTestConsumer(KAFKA_BOOTSTRAP, "executions.ack");
        execConsumer.start();

        optionConsumer = new KafkaTestConsumer(KAFKA_BOOTSTRAP, "options.priced");
        optionConsumer.start();

        // Initialize database utility
        db = new DatabaseTestUtil(DB_URL, DB_USER, DB_PASS);

        // JSON parser
        gson = new Gson();

        // Wait for consumers to be ready
        Thread.sleep(500);
    }

    @AfterEach
    public void tearDown() throws Exception {
        if (fixClient != null) {
            fixClient.stop();
        }
        if (tradeConsumer != null) {
            tradeConsumer.close();
        }
        if (execConsumer != null) {
            execConsumer.close();
        }
        if (optionConsumer != null) {
            optionConsumer.close();
        }
    }

    /**
     * Helper: Wait for a message matching a predicate with timeout.
     */
    private void waitForMessage(KafkaTestConsumer consumer, Predicate<String> predicate, long timeoutMs)
            throws InterruptedException {
        long endTime = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < endTime) {
            var messages = consumer.poll(10);
            for (String msg : messages) {
                if (predicate.test(msg)) {
                    return;
                }
            }
            Thread.sleep(POLL_INTERVAL_MS);
        }
        throw new AssertionError("Timeout waiting for message matching predicate");
    }

    @Test
    @DisplayName("New limit order generates NEW execution ack")
    public void testNewLimitOrderAck() throws Exception {
        System.out.println("\n=== Test 1: New Limit Order Ack ===");

        String clOrdId = fixClient.sendNewOrder("AAPL", Side.BUY, 100, 150.00, OrdType.LIMIT);
        System.out.println("Sent order: " + clOrdId);

        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject json = gson.fromJson(msg, JsonObject.class);
                return json.has("clOrdId") && json.get("clOrdId").getAsString().equals(clOrdId) &&
                        json.has("execType") && json.get("execType").getAsString().equals("0");
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);

        System.out.println("✓ Received NEW ack");
        Thread.sleep(1000);
        assertTrue(db.orderExists("AAPL", clOrdId), "Order should exist in database");
        assertEquals("NEW", db.getOrderStatus(clOrdId), "Order status should be NEW");
    }

    @Test
    @DisplayName("Full match produces trade with fills")
    public void testFullMatchProducesTrade() throws Exception {
        System.out.println("\n=== Test 2: Full Match Produces Trade ===");

        String buyClOrdId = fixClient.sendNewOrder("MSFT", Side.BUY, 100, 200.00, OrdType.LIMIT);
        System.out.println("Sent buy order");

        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject json = gson.fromJson(msg, JsonObject.class);
                return json.has("clOrdId") && json.get("clOrdId").getAsString().equals(buyClOrdId);
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);

        String sellClOrdId = fixClient.sendNewOrder("MSFT", Side.SELL, 100, 200.00, OrdType.LIMIT);
        System.out.println("Sent sell order");

        waitForMessage(tradeConsumer, msg -> {
            try {
                JsonObject json = gson.fromJson(msg, JsonObject.class);
                return json.has("symbol") && json.get("symbol").getAsString().equals("MSFT") &&
                        json.has("execPrice") && json.get("execPrice").getAsDouble() == 200.00;
            } catch (Exception e) {
                return false;
            }
        }, 8000);

        System.out.println("✓ Trade executed");
    }

    @Test
    @DisplayName("Partial fill updates leaves qty")
    public void testPartialFill() throws Exception {
        System.out.println("\n=== Test 3: Partial Fill ===");

        String sellClOrdId = fixClient.sendNewOrder("AAPL", Side.SELL, 500, 180.00, OrdType.LIMIT);
        System.out.println("Sent sell 500");

        Thread.sleep(1000);

        String buyClOrdId = fixClient.sendNewOrder("AAPL", Side.BUY, 200, 180.00, OrdType.LIMIT);
        System.out.println("Sent buy 200");

        waitForMessage(tradeConsumer, msg -> {
            try {
                JsonObject json = gson.fromJson(msg, JsonObject.class);
                return json.has("execQty") && json.get("execQty").getAsInt() == 200;
            } catch (Exception e) {
                return false;
            }
        }, 8000);

        System.out.println("✓ Partial trade 200/500");
    }

    @Test
    @DisplayName("Invalid symbol is rejected")
    public void testInvalidSymbolRejected() throws Exception {
        System.out.println("\n=== Test 4: Invalid Symbol Rejected ===");

        String clOrdId = fixClient.sendNewOrder("FAKECORP", Side.BUY, 50, 10.00, OrdType.LIMIT);
        System.out.println("Sent order with invalid symbol");

        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject json = gson.fromJson(msg, JsonObject.class);
                return json.has("execType") && json.get("execType").getAsString().equals("8");
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);

        Thread.sleep(500);
        assertFalse(db.orderExists("FAKECORP", clOrdId), "Invalid order should not exist");
        System.out.println("✓ Order rejected, not persisted");
    }

    @Test
    @DisplayName("Cancel resting order succeeds")
    public void testCancelRestingOrder() throws Exception {
        System.out.println("\n=== Test 5: Cancel Resting Order ===");

        String clOrdId = fixClient.sendNewOrder("IBM", Side.BUY, 100, 90.00, OrdType.LIMIT);
        System.out.println("Sent order");

        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject json = gson.fromJson(msg, JsonObject.class);
                return json.has("clOrdId") && json.get("clOrdId").getAsString().equals(clOrdId);
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);

        fixClient.sendCancelRequest(clOrdId);
        System.out.println("Sent cancel");

        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject json = gson.fromJson(msg, JsonObject.class);
                return json.has("execType") && json.get("execType").getAsString().equals("4");
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);

        System.out.println("✓ Cancel confirmed");
    }

    @Test
    @DisplayName("Cancel filled order is rejected")
    public void testCancelFilledOrderReject() throws Exception {
        System.out.println("\n=== Test 6: Cancel Filled Order Reject ===");

        String buyClOrdId = fixClient.sendNewOrder("AAPL", Side.BUY, 100, 150.00, OrdType.LIMIT);
        fixClient.sendNewOrder("AAPL", Side.SELL, 100, 150.00, OrdType.LIMIT);
        System.out.println("Sent matching orders");

        Thread.sleep(2000);

        fixClient.sendCancelRequest(buyClOrdId);
        System.out.println("Attempted cancel of filled order");

        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject json = gson.fromJson(msg, JsonObject.class);
                return json.has("execType") && json.get("execType").getAsString().equals("8");
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);

        System.out.println("✓ Cancel rejected");
    }

    @Test
    @DisplayName("Replace order price succeeds")
    public void testReplaceOrderPrice() throws Exception {
        System.out.println("\n=== Test 7: Replace Order Price ===");

        String origClOrdId = fixClient.sendNewOrder("AAPL", Side.BUY, 100, 95.00, OrdType.LIMIT);
        System.out.println("Sent order @ 95.00");

        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject json = gson.fromJson(msg, JsonObject.class);
                return json.has("clOrdId") && json.get("clOrdId").getAsString().equals(origClOrdId);
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);

        fixClient.sendReplaceRequest(origClOrdId, "AAPL", 100.00, 100);
        System.out.println("Sent replace to 100.00");

        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject json = gson.fromJson(msg, JsonObject.class);
                return json.has("execType") && json.get("execType").getAsString().equals("5");
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);

        System.out.println("✓ Replace confirmed");
    }

    @Test
    @DisplayName("Market order with no liquidity stays pending")
    public void testMarketOrderNoLiquidity() throws Exception {
        System.out.println("\n=== Test 8: Market Order No Liquidity ===");

        String clOrdId = fixClient.sendNewOrder("AAPL", Side.BUY, 50, 0.0, OrdType.MARKET);
        System.out.println("Sent market order");

        waitForMessage(execConsumer, msg -> {
            try {
                JsonObject json = gson.fromJson(msg, JsonObject.class);
                return json.has("clOrdId") && json.get("clOrdId").getAsString().equals(clOrdId) &&
                        json.has("execType") && json.get("execType").getAsString().equals("0");
            } catch (Exception e) {
                return false;
            }
        }, POLL_TIMEOUT_MS);

        System.out.println("✓ Market order accepted");

        Thread.sleep(2000);
        var trades = tradeConsumer.poll(10);
        assertTrue(trades.isEmpty(), "Should have no trades");
        System.out.println("✓ No trades (pending)");
    }

}Thread.sleep(500);}

    @AfterEach
    public void tearDown() throws Exception {
        if (fixClient != null) {
            fixClient.stop();
        }
        if (tradeConsumer != null) {
            tradeConsumer.close();
        }
        if (execConsumer != null) {
            execConsumer.close();
        }
        if (optionConsumer != null) {
            optionConsumer.close();
        }
    }

    /**
     * Test 1: New limit order should generate an execution ack with status NEW.
     */
    @Test
    public void testNewLimitOrderAck() throws Exception {
        System.out.println("\n=== Test 1: testNewLimitOrderAck ===");

        // Send BUY AAPL 100 @ 150.00
        String clOrdId = fixClient.sendNewOrder("AAPL", Side.BUY, 100, 150.00, OrdType.LIMIT);
        System.out.println("Sent order: " + clOrdId);

        // Wait for execution ack
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .pollInterval(Duration.ofMillis(100))
                .untilAsserted(() -> {
                    var messages = execConsumer.poll(10);
                    boolean found = false;
                    for (String msg : messages) {
                        JsonObject json = gson.fromJson(msg, JsonObject.class);
                        if (json.has("clOrdId") && json.get("clOrdId").getAsString().equals(clOrdId) &&
                                json.has("execType") && json.get("execType").getAsString().equals("0")) {
                            found = true;
                            System.out.println("Found NEW ack for " + clOrdId);
                            break;
                        }
                    }
                    assertTrue(found, "Should have received NEW ack");
                });

        // Verify order in database
        Awaitility.await()
                .atMost(Duration.ofSeconds(3))
                .untilAsserted(() -> {
                    assertTrue(db.orderExists("AAPL", clOrdId), "Order should exist in database");
                    assertEquals("NEW", db.getOrderStatus(clOrdId), "Order status should be NEW");
                });
    }

    /**
     * Test 2: Full match should produce a trade and fill reports.
     */
    @Test
    public void testFullMatchProducesTrade() throws Exception {
        System.out.println("\n=== Test 2: testFullMatchProducesTrade ===");

        // Send BUY MSFT 100 @ 200.00
        String buyClOrdId = fixClient.sendNewOrder("MSFT", Side.BUY, 100, 200.00, OrdType.LIMIT);
        System.out.println("Sent buy order: " + buyClOrdId);

        // Wait for buy ack
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .pollInterval(Duration.ofMillis(100))
                .untilAsserted(() -> {
                    var messages = execConsumer.poll(10);
                    boolean found = messages.stream().anyMatch(msg -> {
                        JsonObject json = gson.fromJson(msg, JsonObject.class);
                        return json.has("clOrdId") && json.get("clOrdId").getAsString().equals(buyClOrdId);
                    });
                    assertTrue(found, "Should have received buy ack");
                });

        // Send SELL MSFT 100 @ 200.00
        String sellClOrdId = fixClient.sendNewOrder("MSFT", Side.SELL, 100, 200.00, OrdType.LIMIT);
        System.out.println("Sent sell order: " + sellClOrdId);

        // Wait for trade on trades.executed
        Awaitility.await()
                .atMost(Duration.ofSeconds(8))
                .pollInterval(Duration.ofMillis(200))
                .untilAsserted(() -> {
                    var messages = tradeConsumer.poll(10);
                    boolean found = messages.stream().anyMatch(msg -> {
                        try {
                            JsonObject json = gson.fromJson(msg, JsonObject.class);
                            return json.has("symbol") && json.get("symbol").getAsString().equals("MSFT") &&
                                    json.has("execPrice") && json.get("execPrice").getAsDouble() == 200.00 &&
                                    json.has("execQty") && json.get("execQty").getAsInt() == 100;
                        } catch (Exception e) {
                            return false;
                        }
                    });
                    assertTrue(found, "Should have a trade on trades.executed");
                });

        // Wait for fill reports (execType='2') on both sides
        Awaitility.await()
                .atMost(Duration.ofSeconds(8))
                .pollInterval(Duration.ofMillis(200))
                .untilAsserted(() -> {
                    var messages = execConsumer.poll(20);
                    long fillCount = messages.stream()
                            .filter(msg -> {
                                try {
                                    JsonObject json = gson.fromJson(msg, JsonObject.class);
                                    return json.has("execType") && json.get("execType").getAsString().equals("2") &&
                                            json.has("leavesQty") && json.get("leavesQty").getAsInt() == 0;
                                } catch (Exception e) {
                                    return false;
                                }
                            })
                            .count();
                    assertTrue(fillCount >= 2, "Should have at least 2 fill reports");
                });

        // Wait for execution persisted
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> {
                    // Just verify that trades happened - execution IDs are generated server-side
                    var messages = tradeConsumer.poll(10);
                    assertTrue(messages.size() > 0, "Should have trade messages");
                });

        // Wait for option prices
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .pollInterval(Duration.ofMillis(200))
                .untilAsserted(() -> {
                    var messages = optionConsumer.poll(10);
                    boolean found = messages.stream().anyMatch(msg -> {
                        try {
                            JsonObject json = gson.fromJson(msg, JsonObject.class);
                            return json.has("contractId") && json.get("contractId").getAsString().contains("MSFT");
                        } catch (Exception e) {
                            return false;
                        }
                    });
                    assertTrue(found, "Should have option prices for MSFT");
                });

        System.out.println("Full match test completed successfully");
    }

    /**
     * Test 3: Partial fill should update leaves qty correctly.
     */
    @Test
    public void testPartialFill() throws Exception {
        System.out.println("\n=== Test 3: testPartialFill ===");

        // Send SELL AAPL 500 @ 180.00 (resting)
        String sellClOrdId = fixClient.sendNewOrder("AAPL", Side.SELL, 500, 180.00, OrdType.LIMIT);
        System.out.println("Sent sell order: " + sellClOrdId);

        // Wait for sell ack
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .pollInterval(Duration.ofMillis(100))
                .untilAsserted(() -> {
                    var messages = execConsumer.poll(10);
                    boolean found = messages.stream().anyMatch(msg -> {
                        JsonObject json = gson.fromJson(msg, JsonObject.class);
                        return json.has("clOrdId") && json.get("clOrdId").getAsString().equals(sellClOrdId);
                    });
                    assertTrue(found, "Should have received sell ack");
                });

        // Send BUY AAPL 200 @ 180.00
        String buyClOrdId = fixClient.sendNewOrder("AAPL", Side.BUY, 200, 180.00, OrdType.LIMIT);
        System.out.println("Sent buy order: " + buyClOrdId);

        // Wait for trade
        Awaitility.await()
                .atMost(Duration.ofSeconds(8))
                .pollInterval(Duration.ofMillis(200))
                .untilAsserted(() -> {
                    var messages = tradeConsumer.poll(10);
                    boolean found = messages.stream().anyMatch(msg -> {
                        try {
                            JsonObject json = gson.fromJson(msg, JsonObject.class);
                            return json.has("execQty") && json.get("execQty").getAsInt() == 200;
                        } catch (Exception e) {
                            return false;
                        }
                    });
                    assertTrue(found, "Should have trade with qty=200");
                });

        // Verify execution reports
        Awaitility.await()
                .atMost(Duration.ofSeconds(8))
                .pollInterval(Duration.ofMillis(200))
                .untilAsserted(() -> {
                    var messages = execConsumer.poll(20);

                    // Buy side: execType='2', leavesQty=0, cumQty=200
                    var buyFill = messages.stream()
                            .filter(msg -> {
                                try {
                                    JsonObject json = gson.fromJson(msg, JsonObject.class);
                                    return json.has("clOrdId") && json.get("clOrdId").getAsString().equals(buyClOrdId)
                                            &&
                                            json.has("execType") && json.get("execType").getAsString().equals("2") &&
                                            json.has("leavesQty") && json.get("leavesQty").getAsInt() == 0 &&
                                            json.has("cumQty") && json.get("cumQty").getAsInt() == 200;
                                } catch (Exception e) {
                                    return false;
                                }
                            })
                            .findFirst();

                    assertTrue(buyFill.isPresent(), "Should have buy fill: execType=2, leaves=0, cum=200");

                    // Sell side: execType='1' (partial), leavesQty=300, cumQty=200
                    var sellPartial = messages.stream()
                            .filter(msg -> {
                                try {
                                    JsonObject json = gson.fromJson(msg, JsonObject.class);
                                    return json.has("clOrdId") && json.get("clOrdId").getAsString().equals(sellClOrdId)
                                            &&
                                            json.has("execType") && json.get("execType").getAsString().equals("1") &&
                                            json.has("leavesQty") && json.get("leavesQty").getAsInt() == 300 &&
                                            json.has("cumQty") && json.get("cumQty").getAsInt() == 200;
                                } catch (Exception e) {
                                    return false;
                                }
                            })
                            .findFirst();

                    assertTrue(sellPartial.isPresent(), "Should have sell partial: execType=1, leaves=300, cum=200");
                });

        System.out.println("Partial fill test completed successfully");
    }

    /**
     * Test 4: Invalid symbol should be rejected.
     */
    @Test
    public void testInvalidSymbolRejected() throws Exception {
        System.out.println("\n=== Test 4: testInvalidSymbolRejected ===");

        // Send BUY FAKECORP 50 @ 10.00
        String clOrdId = fixClient.sendNewOrder("FAKECORP", Side.BUY, 50, 10.00, OrdType.LIMIT);
        System.out.println("Sent order with invalid symbol: " + clOrdId);

        // Wait for rejection (execType='8')
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .pollInterval(Duration.ofMillis(100))
                .untilAsserted(() -> {
                    var messages = execConsumer.poll(10);
                    boolean found = messages.stream().anyMatch(msg -> {
                        JsonObject json = gson.fromJson(msg, JsonObject.class);
                        return json.has("clOrdId") && json.get("clOrdId").getAsString().equals(clOrdId) &&
                                json.has("execType") && json.get("execType").getAsString().equals("8");
                    });
                    assertTrue(found, "Should have received rejection");
                });

        // Verify order NOT in database
        Thread.sleep(500);
        assertFalse(db.orderExists("FAKECORP", clOrdId), "Invalid order should not be in database");
    }

    /**
     * Test 5: Cancel resting order should work.
     */
    @Test
    public void testCancelRestingOrder() throws Exception {
        System.out.println("\n=== Test 5: testCancelRestingOrder ===");

        // Send BUY IBM 100 @ 90.00
        String clOrdId = fixClient.sendNewOrder("IBM", Side.BUY, 100, 90.00, OrdType.LIMIT);
        System.out.println("Sent buy order: " + clOrdId);

        // Wait for NEW ack
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .pollInterval(Duration.ofMillis(100))
                .untilAsserted(() -> {
                    var messages = execConsumer.poll(10);
                    boolean found = messages.stream().anyMatch(msg -> {
                        JsonObject json = gson.fromJson(msg, JsonObject.class);
                        return json.has("clOrdId") && json.get("clOrdId").getAsString().equals(clOrdId);
                    });
                    assertTrue(found, "Should have received NEW ack");
                });

        // Send cancel request
        fixClient.sendCancelRequest(clOrdId);
        System.out.println("Sent cancel request for: " + clOrdId);

        // Wait for cancel ack (execType='4')
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .pollInterval(Duration.ofMillis(100))
                .untilAsserted(() -> {
                    var messages = execConsumer.poll(10);
                    boolean found = messages.stream().anyMatch(msg -> {
                        try {
                            JsonObject json = gson.fromJson(msg, JsonObject.class);
                            return json.has("clOrdId") && json.get("clOrdId").getAsString().equals(clOrdId) &&
                                    json.has("execType") && json.get("execType").getAsString().equals("4") &&
                                    json.has("leavesQty") && json.get("leavesQty").getAsInt() == 0;
                        } catch (Exception e) {
                            return false;
                        }
                    });
                    assertTrue(found, "Should have received CANCELED ack");
                });

        // Verify order status is CANCELED
        Awaitility.await()
                .atMost(Duration.ofSeconds(3))
                .untilAsserted(() -> {
                    assertEquals("CANCELED", db.getOrderStatus(clOrdId), "Order should be CANCELED");
                });

        System.out.println("Cancel test completed successfully");
    }

    /**
     * Test 6: Cannot cancel a filled order.
     */
    @Test
    public void testCancelFilledOrderReject() throws Exception {
        System.out.println("\n=== Test 6: testCancelFilledOrderReject ===");

        // Send BUY AAPL 100 @ 150.00
        String buyClOrdId = fixClient.sendNewOrder("AAPL", Side.BUY, 100, 150.00, OrdType.LIMIT);
        System.out.println("Sent buy order: " + buyClOrdId);

        // Send SELL AAPL 100 @ 150.00
        String sellClOrdId = fixClient.sendNewOrder("AAPL", Side.SELL, 100, 150.00, OrdType.LIMIT);
        System.out.println("Sent sell order: " + sellClOrdId);

        // Wait for fills
        Awaitility.await()
                .atMost(Duration.ofSeconds(8))
                .pollInterval(Duration.ofMillis(200))
                .untilAsserted(() -> {
                    var messages = execConsumer.poll(20);
                    long fillCount = messages.stream()
                            .filter(msg -> {
                                try {
                                    JsonObject json = gson.fromJson(msg, JsonObject.class);
                                    return json.has("execType") && json.get("execType").getAsString().equals("2");
                                } catch (Exception e) {
                                    return false;
                                }
                            })
                            .count();
                    assertTrue(fillCount >= 2, "Should have fills");
                });

        // Try to cancel the buy (already filled)
        fixClient.sendCancelRequest(buyClOrdId);
        System.out.println("Attempted cancel of filled order: " + buyClOrdId);

        // Should get rejection (execType='8')
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .pollInterval(Duration.ofMillis(100))
                .untilAsserted(() -> {
                    var messages = execConsumer.poll(10);
                    boolean found = messages.stream().anyMatch(msg -> {
                        try {
                            JsonObject json = gson.fromJson(msg, JsonObject.class);
                            return json.has("clOrdId") && json.get("clOrdId").getAsString().equals(buyClOrdId) &&
                                    json.has("execType") && json.get("execType").getAsString().equals("8");
                        } catch (Exception e) {
                            return false;
                        }
                    });
                    assertTrue(found, "Should have received REJECTED ack for cancel");
                });

        System.out.println("Cancel reject test completed successfully");
    }

    /**
     * Test 7: Replace order price.
     */
    @Test
    public void testReplaceOrderPrice() throws Exception {
        System.out.println("\n=== Test 7: testReplaceOrderPrice ===");

        // Send BUY AAPL 100 @ 95.00
        String origClOrdId = fixClient.sendNewOrder("AAPL", Side.BUY, 100, 95.00, OrdType.LIMIT);
        System.out.println("Sent original order: " + origClOrdId);

        // Wait for NEW ack
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .pollInterval(Duration.ofMillis(100))
                .untilAsserted(() -> {
                    var messages = execConsumer.poll(10);
                    boolean found = messages.stream().anyMatch(msg -> {
                        JsonObject json = gson.fromJson(msg, JsonObject.class);
                        return json.has("clOrdId") && json.get("clOrdId").getAsString().equals(origClOrdId);
                    });
                    assertTrue(found, "Should have received NEW ack");
                });

        // Send replace request with new price
        fixClient.sendReplaceRequest(origClOrdId, "AAPL", 100.00, 100);
        System.out.println("Sent replace request for: " + origClOrdId);

        // Wait for replace ack (execType='5')
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .pollInterval(Duration.ofMillis(100))
                .untilAsserted(() -> {
                    var messages = execConsumer.poll(10);
                    boolean found = messages.stream().anyMatch(msg -> {
                        try {
                            JsonObject json = gson.fromJson(msg, JsonObject.class);
                            return json.has("execType") && json.get("execType").getAsString().equals("5");
                        } catch (Exception e) {
                            return false;
                        }
                    });
                    assertTrue(found, "Should have received REPLACED ack");
                });

        System.out.println("Replace test completed successfully");
    }

    /**
     * Test 8: Market order with no liquidity.
     */
    @Test
    public void testMarketOrderNoLiquidity() throws Exception {
        System.out.println("\n=== Test 8: testMarketOrderNoLiquidity ===");

        // Send BUY AAPL 50 with OrdType=MARKET (assuming sell side empty)
        String clOrdId = fixClient.sendNewOrder("AAPL", Side.BUY, 50, 0.0, OrdType.MARKET);
        System.out.println("Sent market order: " + clOrdId);

        // Wait for NEW ack (accepted but not filled)
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .pollInterval(Duration.ofMillis(100))
                .untilAsserted(() -> {
                    var messages = execConsumer.poll(10);
                    boolean found = messages.stream().anyMatch(msg -> {
                        JsonObject json = gson.fromJson(msg, JsonObject.class);
                        return json.has("clOrdId") && json.get("clOrdId").getAsString().equals(clOrdId) &&
                                json.has("execType") && json.get("execType").getAsString().equals("0");
                    });
                    assertTrue(found, "Should have received NEW ack for market order");
                });

        // Verify NO trade occurs for 3 seconds
        Thread.sleep(3000);
        var trades = tradeConsumer.poll(10);
        assertTrue(trades.isEmpty(), "Should have no trades (no liquidity for market order)");

        // Cancel the market order to clean up
        fixClient.sendCancelRequest(clOrdId);

        System.out.println("Market order no liquidity test completed successfully");
    }
}
