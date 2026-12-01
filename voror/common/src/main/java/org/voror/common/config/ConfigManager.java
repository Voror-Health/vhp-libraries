package org.voror.common.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ConfigManager {

    private static final Logger LOG = LoggerFactory.getLogger(ConfigManager.class);
    private static volatile ConfigManager instance;
    private final Map<String, String> config = new HashMap<>();
    private final String appId;
    private final String appSubId;
    // Config DB connection details for cross-app lookups
    private String configJdbcUrl;
    private String configUsername;
    private String configPassword;

    public static void initialize(String appId, String appSubId, ConfigSource... sources) {
        instance = new ConfigManager(appId, appSubId, sources);
    }

    public static ConfigManager getInstance() {
        if (instance == null) throw new IllegalStateException("ConfigManager not initialized");
        return instance;
    }

    public static void reset() {
        instance = null;
    }

    private ConfigManager(String appId, String appSubId, ConfigSource[] sources) {
        this.appId = appId;
        this.appSubId = appSubId;
        for (ConfigSource source : sources) {
            // Extract config DB connection details from DbConfigLoader
            if (source instanceof DbConfigLoader) {
                DbConfigLoader dbLoader = (DbConfigLoader) source;
                this.configJdbcUrl = dbLoader.getJdbcUrl();
                this.configUsername = dbLoader.getUsername();
                this.configPassword = dbLoader.getPassword();
            }
            source.load().forEach(this.config::put);
        }
        loadEnvOverrides();
    }

    public String getAppId() { return appId; }
    public String getAppSubId() { return appSubId; }

    public String getProperty(String key) {
        return config.get(key);
    }

    public Optional<String> getOptionalProperty(String key) {
        return Optional.ofNullable(config.get(key));
    }

    public String getRequiredProperty(String key) {
        String value = config.get(key);
        if (value == null) throw new ConfigManagerException("Missing required config: " + key);
        return value;
    }

    public int getIntProperty(String key, int defaultValue) {
        String value = config.get(key);
        return value != null ? Integer.parseInt(value) : defaultValue;
    }

    public boolean getBooleanProperty(String key, boolean defaultValue) {
        String value = config.get(key);
        return value != null ? Boolean.parseBoolean(value) : defaultValue;
    }

    /**
     * Look up a config value from a different app's config in the DB.
     * Used for cross-app config lookups (e.g., subscriber configs in db_subscriber app).
     */
    JsonNode getPropertyFromAppAsJson(String configId, String appId) {
        if (configJdbcUrl == null) {
            LOG.error("Config lookup {}: no config DB connection available for cross-app lookup", configId);
            return null;
        }
        // Ensure JDBC driver is loaded
        try {
            if (configJdbcUrl.startsWith("jdbc:mysql:")) {
                Class.forName("com.mysql.cj.jdbc.Driver");
            }
        } catch (ClassNotFoundException e) {
            LOG.error("JDBC driver not found for config DB URL: {}", configJdbcUrl, e);
            return null;
        }
        try (Connection conn = java.sql.DriverManager.getConnection(configJdbcUrl, configUsername, configPassword)) {
            try (PreparedStatement stmt = conn.prepareStatement(
                    "SELECT config_data FROM config WHERE app_id = ? AND config_id = ?")) {
                stmt.setString(1, appId);
                stmt.setString(2, configId);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        String value = rs.getString("config_data");
                        LOG.info("Config lookup {}: found in app '{}' (length={})", configId, appId, value != null ? value.length() : 0);
                        if (value != null && !value.isEmpty()) {
                            return MAPPER.readTree(value);
                        }
                    } else {
                        LOG.info("Config lookup {}: no row for app_id='{}', config_id='{}'", configId, appId, configId);
                    }
                }
            }
        } catch (Exception e) {
            LOG.error("Failed to look up config {} from app {}", configId, appId, e);
        }
        return null;
    }

    private void loadEnvOverrides() {
        config.replaceAll((k, v) -> resolveEnvVars(v));
    }

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * Get a property value parsed as a JSON node.
     * @param key the config key
     * @return the parsed JSON node, or null if the property is not found or not valid JSON
     */
    public JsonNode getPropertyAsJson(String key) {
        String value = config.get(key);
        if (value == null || value.isEmpty()) return null;
        try {
            return MAPPER.readTree(value);
        } catch (Exception e) {
            throw new ConfigManagerException("Failed to parse JSON for config key: " + key, e);
        }
    }

    /**
     * Get all config keys that match a given app prefix.
     * In the old system, configs were keyed by app_id + app_sub_id.
     * This returns all keys in the loaded config map.
     * @return map of all loaded config key-value pairs
     */
    public Map<String, String> getAllConfigurations() {
        return new HashMap<>(config);
    }

    /**
     * Get a property value parsed as a JSON node.
     * @param configId the configuration key (matches DB config_id)
     * @return the parsed JSON node, or null if not found
     */
    public static JsonNode getConfigurationAsJson(String configId) {
        return getConfigurationAsJson(configId, null);
    }

    /**
     * Get a property value parsed as a JSON node.
     * @param configId the configuration key (matches DB config_id)
     * @param appId the application ID (matches DB app_id)
     * @return the parsed JSON node, or null if not found
     */
    public static JsonNode getConfigurationAsJson(String configId, String appId) {
        String value = getInstance().getProperty(configId);
        if (value != null && !value.isEmpty()) {
            LOG.debug("Config lookup {}: found in current app config", configId);
            try {
                return MAPPER.readTree(value);
            } catch (Exception e) {
                throw new ConfigManagerException("Failed to parse JSON for config key: " + configId, e);
            }
        }
        // If not found in current app's config, try to look up from the specified app's config in DB
        if (appId != null && !appId.equals(getInstance().getAppId())) {
            LOG.info("Config lookup {}: not in current app '{}', querying DB for app '{}'", configId, getInstance().getAppId(), appId);
            return getInstance().getPropertyFromAppAsJson(configId, appId);
        }
        LOG.info("Config lookup {}: not found, appId matches current app", configId);
        return null;
    }

    /**
     * Get a configuration value by config ID and app ID.
     * @param configId the configuration key (matches DB config_id)
     * @param appId the application ID (matches DB app_id)
     * @return the configuration value, or null if not found
     */
    public static String getConfiguration(String configId, String appId) {
        return getInstance().getProperty(configId);
    }

    /**
     * Get a configuration value by key.
     * @param key the configuration key
     * @return the configuration value, or null if not found
     */
    public static String getConfiguration(String key) {
        return getInstance().getProperty(key);
    }

    private String resolveEnvVars(String value) {
        if (value == null) return null;
        Pattern pattern = Pattern.compile("\\$\\{([^}]+)\\}");
        Matcher matcher = pattern.matcher(value);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String envVar = matcher.group(1);
            String envValue = System.getenv(envVar);
            matcher.appendReplacement(result, envValue != null ? envValue : matcher.group(0));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    public static Map<String, String> getConfigurations(String appId) {
        return new HashMap<>(getInstance().config);
    }

    public static List<ConfigHistory> getConfigurationHistory(String appId, String configId) {
        return List.of();
    }

    public static void setConfiguration(String configId, String value) {
        getInstance().config.put(configId, value);
    }

    public static void setConfiguration(String configId, String appId, String value) {
        getInstance().config.put(configId, value);
    }

    public static void deleteConfiguration(String configId, String appId) {
        getInstance().config.remove(configId);
    }

    public static Set<String> getAppIds() {
        return Set.of(getInstance().appId);
    }
}
