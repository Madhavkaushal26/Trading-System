package com.trading.utils;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

/**
 * Utility for querying the trading system database.
 */
public class DatabaseTestUtil {

    private final String url;
    private final String username;
    private final String password;

    public DatabaseTestUtil(String url, String username, String password) {
        this.url = url;
        this.username = username;
        this.password = password;
    }

    /**
     * Get a connection to the test database.
     */
    private Connection getConnection() throws Exception {
        Class.forName("org.postgresql.Driver");
        return DriverManager.getConnection(url, username, password);
    }

    /**
     * Check if an order exists with the given properties.
     */
    public boolean orderExists(String symbol, String orderId) throws Exception {
        try (Connection conn = getConnection();
                Statement stmt = conn.createStatement()) {
            String sql = String.format(
                    "SELECT 1 FROM orders WHERE symbol='%s' AND order_id='%s'",
                    symbol, orderId);
            ResultSet rs = stmt.executeQuery(sql);
            return rs.next();
        }
    }

    /**
     * Get order status.
     */
    public String getOrderStatus(String orderId) throws Exception {
        try (Connection conn = getConnection();
                Statement stmt = conn.createStatement()) {
            String sql = String.format("SELECT status FROM orders WHERE order_id='%s'", orderId);
            ResultSet rs = stmt.executeQuery(sql);
            if (rs.next()) {
                return rs.getString("status");
            }
        }
        return null;
    }

    /**
     * Check if an execution exists.
     */
    public boolean executionExists(String execId) throws Exception {
        try (Connection conn = getConnection();
                Statement stmt = conn.createStatement()) {
            String sql = String.format("SELECT 1 FROM executions WHERE exec_id='%s'", execId);
            ResultSet rs = stmt.executeQuery(sql);
            return rs.next();
        }
    }

    /**
     * Clear orders and executions for a clean test.
     */
    public void cleanup() throws Exception {
        try (Connection conn = getConnection();
                Statement stmt = conn.createStatement()) {
            stmt.execute("TRUNCATE TABLE executions CASCADE");
            stmt.execute("TRUNCATE TABLE orders CASCADE");
        }
    }
}
