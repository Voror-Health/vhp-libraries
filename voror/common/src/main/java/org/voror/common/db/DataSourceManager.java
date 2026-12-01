package org.voror.common.db;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class DataSourceManager {

    private static final String PRIMARY = "primary";
    private static final Map<String, HikariDataSource> pools = new ConcurrentHashMap<>();

    public static void initialize(String jdbcUrl, String username, String password,
                                    int minIdle, int maxPoolSize) {
        initialize(PRIMARY, jdbcUrl, username, password, minIdle, maxPoolSize);
    }

    public static void initialize(String name, String jdbcUrl, String username, String password,
                                     int minIdle, int maxPoolSize) {
        // Idempotent: skip if pool already exists and is open
        HikariDataSource existing = pools.get(name);
        if (existing != null && !existing.isClosed()) {
            return;
        }
        // Remove closed pool so putIfAbsent can insert a new one
        if (existing != null) {
            pools.remove(name, existing);
        }
        HikariDataSource newDs = createDataSource(name, jdbcUrl, username, password, minIdle, maxPoolSize);
        HikariDataSource prev = pools.putIfAbsent(name, newDs);
        if (prev != null) {
            // Another thread won the race, close ours
            if (!newDs.isClosed()) {
                newDs.close();
            }
        }
    }

    private static HikariDataSource createDataSource(String name, String jdbcUrl, String username, String password,
                                                         int minIdle, int maxPoolSize) {
        HikariConfig config = new HikariConfig();
        config.setPoolName(name);
        config.setJdbcUrl(jdbcUrl);
        config.setUsername(username);
        config.setPassword(password);
        config.setMinimumIdle(minIdle);
        config.setMaximumPoolSize(maxPoolSize);
        config.setConnectionTimeout(30000);
        config.setIdleTimeout(600000);
        config.setMaxLifetime(1800000);
        config.setLeakDetectionThreshold(5000); // Original: 5s leak detection threshold
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        return new HikariDataSource(config);
    }

    public static Connection getConnection() throws SQLException {
        return getConnection(PRIMARY);
    }

    public static Connection getConnection(String name) throws SQLException {
        HikariDataSource ds = pools.get(name);
        if (ds == null) throw new IllegalStateException("DataSource '" + name + "' not initialized");
        return ds.getConnection();
    }

    public static void shutdown() {
        pools.values().forEach(ds -> {
            if (!ds.isClosed()) ds.close();
        });
        pools.clear();
    }

    public static void setDataSourceForTest(HikariDataSource testDataSource) {
        setDataSourceForTest(PRIMARY, testDataSource);
    }

    public static void setDataSourceForTest(String name, HikariDataSource testDataSource) {
        HikariDataSource existing = pools.get(name);
        if (existing != null && !existing.isClosed()) {
            existing.close();
        }
        if (testDataSource != null) {
            pools.put(name, testDataSource);
        } else {
            pools.remove(name);
        }
    }

    public static boolean hasPool(String name) {
        HikariDataSource ds = pools.get(name);
        return ds != null && !ds.isClosed();
    }
}
