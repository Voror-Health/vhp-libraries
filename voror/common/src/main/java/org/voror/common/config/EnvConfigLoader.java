package org.voror.common.config;

import java.util.Map;
import java.util.HashMap;

public class EnvConfigLoader implements ConfigSource {

    private final String prefix;

    public EnvConfigLoader() {
        this.prefix = "";
    }

    public EnvConfigLoader(String prefix) {
        this.prefix = prefix != null ? prefix.toUpperCase() + "_" : "";
    }

    @Override
    public Map<String, String> load() {
        Map<String, String> result = new HashMap<>();
        Map<String, String> env = System.getenv();
        for (Map.Entry<String, String> entry : env.entrySet()) {
            String key = entry.getKey();
            if (key.startsWith(prefix)) {
                String strippedKey = key.substring(prefix.length());
                result.put(strippedKey.toLowerCase(), entry.getValue());
            } else if (prefix.isEmpty() && key.startsWith("CONFIG_")) {
                // Strip CONFIG_ prefix so CONFIG_JDBC_URL -> jdbc.url, CONFIG_AUDIT_JDBC_URL -> audit.jdbc.url, etc.
                String configKey = key.substring("CONFIG_".length());
                // Replace all underscores with dots (e.g., AUDIT_JDBC_URL -> audit.jdbc.url)
                configKey = configKey.replace('_', '.').toLowerCase();
                result.put(configKey, entry.getValue());
            }
        }
        return result;
    }

    @Override
    public String getType() { return "env"; }
}
