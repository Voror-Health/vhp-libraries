package org.voror.common.dsm;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;

public class DsmConnectionManager {

    private static final Logger log = LoggerFactory.getLogger(DsmConnectionManager.class);

    private static volatile HikariDataSource dataSource;

    public static void initialize(DsmConfig config) {
        if (dataSource != null && !dataSource.isClosed()) {
            log.warn("DSM connection already initialized, shutting down existing pool");
            shutdown();
        }

        HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setJdbcUrl(config.getUrl());
        hikariConfig.setUsername(config.getUsername());
        hikariConfig.setPassword(config.getPassword() != null ? config.getPassword() : "");
        hikariConfig.setMinimumIdle(1);
        hikariConfig.setMaximumPoolSize(5);
        hikariConfig.setIdleTimeout(600_000);
        hikariConfig.setMaxLifetime(1_800_000);
        hikariConfig.setConnectionTimeout(5_000);
        hikariConfig.setPoolName("DsmHikariPool");

        // MySQL-specific settings
        hikariConfig.addDataSourceProperty("cachePrepStmts", "true");
        hikariConfig.addDataSourceProperty("prepStmtCacheSize", "250");
        hikariConfig.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        hikariConfig.addDataSourceProperty("useServerPrepStmts", "true");

        try {
            dataSource = new HikariDataSource(hikariConfig);
            log.info("DSM connection pool initialized: {}", config.getUrl());
        } catch (Exception e) {
            log.error("Failed to initialize DSM connection pool", e);
            throw new RuntimeException("Failed to initialize DSM connection pool", e);
        }
    }

    public static Connection getConnection() throws SQLException {
        if (dataSource == null || dataSource.isClosed()) {
            throw new IllegalStateException(
                    "DSM connection not initialized. Call DsmConnectionManager.initialize() first.");
        }
        return dataSource.getConnection();
    }

    public static void shutdown() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            log.info("DSM connection pool shut down");
        }
        dataSource = null;
    }

    public static boolean isInitialized() {
        return dataSource != null && !dataSource.isClosed();
    }
}
