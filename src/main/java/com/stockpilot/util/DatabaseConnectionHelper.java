package com.stockpilot.util;

import com.stockpilot.exception.DataAccessException;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseConnectionHelper {
    private static final String URL = "jdbc:h2:./db/stockpilot;DB_CLOSE_DELAY=-1;AUTO_SERVER=TRUE";
    private static final String USER = "sa";
    private static final String PASSWORD = "";

    private static final ThreadLocal<Connection> threadLocalConnection = new ThreadLocal<>();

    static {
        // Register H2 driver
        try {
            Class.forName("org.h2.Driver");
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("H2 Database driver not found in classpath.", e);
        }
    }

    /**
     * Obtains a Connection.
     * If a transaction is active on the current thread, returns a connection proxy that
     * ignores close() calls to allow safe try-with-resources usage inside DAO methods.
     */
    public static Connection getConnection() throws SQLException {
        Connection txConn = threadLocalConnection.get();
        if (txConn != null && !txConn.isClosed()) {
            return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if ("close".equals(method.getName())) {
                        // Ignore close() for transactional connection.
                        // The actual connection will be closed when endTransaction() is called.
                        return null;
                    }
                    try {
                        return method.invoke(txConn, args);
                    } catch (java.lang.reflect.InvocationTargetException e) {
                        throw e.getCause();
                    }
                }
            );
        }
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    /**
     * Starts a transaction on the current thread.
     */
    public static void startTransaction() {
        try {
            Connection conn = DriverManager.getConnection(URL, USER, PASSWORD);
            conn.setAutoCommit(false);
            threadLocalConnection.set(conn);
        } catch (SQLException e) {
            throw new DataAccessException("Failed to start transaction.", e);
        }
    }

    /**
     * Commits the active transaction on the current thread.
     */
    public static void commit() {
        Connection conn = threadLocalConnection.get();
        if (conn != null) {
            try {
                conn.commit();
            } catch (SQLException e) {
                throw new DataAccessException("Failed to commit transaction.", e);
            }
        }
    }

    /**
     * Rolls back the active transaction on the current thread.
     */
    public static void rollback() {
        Connection conn = threadLocalConnection.get();
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException e) {
                // Log and swallow to avoid hiding original exception during rollback
                System.err.println("Warning: Rollback failed: " + e.getMessage());
            }
        }
    }

    /**
     * Ends the active transaction and closes the underlying connection.
     */
    public static void endTransaction() {
        Connection conn = threadLocalConnection.get();
        if (conn != null) {
            try {
                if (!conn.isClosed()) {
                    conn.close();
                }
            } catch (SQLException e) {
                System.err.println("Warning: Failed to close connection at end of transaction: " + e.getMessage());
            } finally {
                threadLocalConnection.remove();
            }
        }
    }

    /**
     * Checks if tables exist, and runs schema.sql if they do not.
     */
    public static void initializeDatabase() {
        try (Connection conn = DriverManager.getConnection(URL, USER, PASSWORD);
             Statement stmt = conn.createStatement()) {

            boolean tablesExist = false;
            try (var rs = conn.getMetaData().getTables(null, null, "PRODUCTS", null)) {
                if (rs.next()) {
                    tablesExist = true;
                }
            }

            if (!tablesExist) {
                System.out.println("Initializing database schema...");
                try (InputStream is = DatabaseConnectionHelper.class.getResourceAsStream("/schema.sql")) {
                    if (is == null) {
                        throw new RuntimeException("schema.sql not found in resources!");
                    }
                    String sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                    // Split SQL script by semicolons, ignoring quotes/etc for simple statements
                    String[] statements = sql.split(";");
                    for (String sqlStatement : statements) {
                        String trimmed = sqlStatement.trim();
                        if (!trimmed.isEmpty()) {
                            stmt.execute(trimmed);
                        }
                    }
                    System.out.println("Database schema initialized successfully.");
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Error initializing database schema", e);
        }
    }
}
