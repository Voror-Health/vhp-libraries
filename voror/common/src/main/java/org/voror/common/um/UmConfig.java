package org.voror.common.um;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.voror.common.config.ConfigManager;

public class UmConfig {

    private static final Logger log = LoggerFactory.getLogger(UmConfig.class);
    private static final String CONFIG_KEY = "db_user_manager";

    private final String url;
    private final String username;
    private final String password;

    public UmConfig(String url, String username, String password) {
        this.url = url;
        this.username = username;
        this.password = password;
    }

    public static UmConfig loadFromConfig() {
        try {
            String json = ConfigManager.getInstance().getProperty(CONFIG_KEY);
            if (json == null || json.isBlank()) {
                throw new IllegalStateException(
                        "User Manager config not found: key '" + CONFIG_KEY + "' must be set in the config table");
            }

            ObjectMapper mapper = new ObjectMapper();
            JsonNode node = mapper.readTree(json.trim());

            String url = node.has("url") ? node.get("url").asText() : null;
            String username = node.has("username") ? node.get("username").asText() : null;
            String password = node.has("password") ? node.get("password").asText() : null;

            if (url == null || username == null) {
                throw new IllegalStateException(
                        "User Manager config missing required fields: url and username must be present");
            }

            log.info("Loaded User Manager DB config from config table key '{}'", CONFIG_KEY);
            return new UmConfig(url, username, password);
        } catch (Exception e) {
            throw new RuntimeException("Failed to load User Manager configuration", e);
        }
    }

    public String getUrl() {
        return url;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }
}
