package org.voror.common.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

public class DbConfigLoader implements ConfigSource {

    private final String appId;
    private final String jdbcUrl;
    private final String username;
    private final String password;

    public DbConfigLoader(String appId, String jdbcUrl, String username, String password) {
        this.appId = appId;
        this.jdbcUrl = jdbcUrl;
        this.username = username;
        this.password = password;
    }

    /**
     * Convenience constructor that reads config DB credentials from environment variables.
     * Expects: CONFIG_JDBC_URL, CONFIG_JDBC_USERNAME, CONFIG_JDBC_PASSWORD
     */
    public DbConfigLoader(String appId) {
        this(appId,
              System.getenv("CONFIG_JDBC_URL"),
              System.getenv("CONFIG_JDBC_USERNAME"),
              System.getenv("CONFIG_JDBC_PASSWORD"));
    }

    /**
     * Constructor that reads config DB credentials from environment variables,
     * using the given configId to look up the JDBC URL from ConfigManager.
     * @param appId the application identifier
     * @param configId ignored (kept for API compatibility)
     */
    public DbConfigLoader(String appId, String configId) {
        this(appId,
              System.getenv("CONFIG_JDBC_URL"),
              System.getenv("CONFIG_JDBC_USERNAME"),
              System.getenv("CONFIG_JDBC_PASSWORD"));
    }

    @Override
    public Map<String, String> load() {
        Map<String, String> result = new HashMap<>();
        String sql = "SELECT config_id, config_data FROM config WHERE app_id = ? OR app_id = 'global'";
        ensureDriverLoaded(jdbcUrl);
        try (Connection conn = DriverManager.getConnection(jdbcUrl, username, password);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, appId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String key = rs.getString("config_id");
                    String value = rs.getString("config_data");
                    result.put(key, value);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to load config from DB", e);
        }
        System.out.println("[DbConfigLoader] Loaded " + result.size() + " config entries for app_id='" + appId
            + "' from " + jdbcUrl + ": keys=" + result.keySet());
        return result;
    }

    private void ensureDriverLoaded(String url) {
        if (url == null || url.isEmpty()) {
            throw new RuntimeException("JDBC URL is null or empty. Set CONFIG_JDBC_URL environment variable (e.g., jdbc:mysql://localhost:3306/config)");
        }
        String driver = null;
        if (url.startsWith("jdbc:mysql:")) driver = "com.mysql.cj.jdbc.Driver";
        else if (url.startsWith("jdbc:sqlserver:")) driver = "com.microsoft.sqlserver.jdbc.SQLServerDriver";
        if (driver != null) {
            try {
                Class.forName(driver);
            } catch (ClassNotFoundException e) {
                throw new RuntimeException("JDBC driver not found for URL: " + url, e);
            }
        }
    }

    @Override
    public String getType() { return "db"; }

    public String getJdbcUrl() { return jdbcUrl; }
    public String getUsername() { return username; }
    public String getPassword() { return password; }
}
