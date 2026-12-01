package org.voror.common.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ConfigManagerTest {

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        ConfigManager.reset();
    }

    @AfterEach
    void tearDown() {
        ConfigManager.reset();
    }

    private ConfigSource of(String type, Map<String, String> entries) {
        return new ConfigSource() {
            @Override public Map<String, String> load() { return entries; }
            @Override public String getType() { return type; }
        };
    }

    @Test
    void testGetPropertyFromSource() {
        ConfigSource source = of("test", Map.of("db.url", "jdbc:mysql://localhost:3306/test", "db.user", "admin"));
        ConfigManager.initialize("test-app", "instance-1", source);

        assertEquals("jdbc:mysql://localhost:3306/test", ConfigManager.getInstance().getProperty("db.url"));
        assertEquals("admin", ConfigManager.getInstance().getProperty("db.user"));
    }

    @Test
    void testLayeredConfigResolution() {
        ConfigSource dbSource = of("db", Map.of("key1", "db-value", "key2", "db-value2"));
        ConfigSource yamlSource = of("yaml", Map.of("key1", "yaml-value", "key3", "yaml-value3"));

        ConfigManager.initialize("test-app", "instance-1", dbSource, yamlSource);

        assertEquals("yaml-value", ConfigManager.getInstance().getProperty("key1"));
        assertEquals("db-value2", ConfigManager.getInstance().getProperty("key2"));
        assertEquals("yaml-value3", ConfigManager.getInstance().getProperty("key3"));
    }

    @Test
    void testGetRequiredProperty() {
        ConfigSource source = of("test", Map.of("required.key", "value"));
        ConfigManager.initialize("test-app", "instance-1", source);

        assertEquals("value", ConfigManager.getInstance().getRequiredProperty("required.key"));
        assertThrows(ConfigManagerException.class,
                () -> ConfigManager.getInstance().getRequiredProperty("missing.key"));
    }

    @Test
    void testGetIntProperty() {
        ConfigSource source = of("test", Map.of("port", "8080"));
        ConfigManager.initialize("test-app", "instance-1", source);

        assertEquals(8080, ConfigManager.getInstance().getIntProperty("port", 0));
        assertEquals(9090, ConfigManager.getInstance().getIntProperty("missing.port", 9090));
    }

    @Test
    void testGetBooleanProperty() {
        ConfigSource source = of("test", Map.of("enabled", "true", "disabled", "false"));
        ConfigManager.initialize("test-app", "instance-1", source);

        assertTrue(ConfigManager.getInstance().getBooleanProperty("enabled", false));
        assertFalse(ConfigManager.getInstance().getBooleanProperty("disabled", true));
        assertTrue(ConfigManager.getInstance().getBooleanProperty("missing", true));
    }

    @Test
    void testEnvVarResolution() {
        ConfigSource source = of("test", Map.of("key", "${PATH}"));
        ConfigManager.initialize("test-app", "instance-1", source);

        String resolved = ConfigManager.getInstance().getProperty("key");
        assertNotNull(resolved);
        assertFalse(resolved.contains("${"));
    }

    @Test
    void testYamlConfigLoader(@TempDir Path tmpDir) throws IOException {
        Path yamlFile = tmpDir.resolve("config.yaml");
        Files.writeString(yamlFile, """
                database:
                  url: jdbc:mysql://localhost:3306/test
                  username: admin
                  pool:
                    minIdle: 2
                    maxPoolSize: 10
                auth:
                  gateway-host: http://localhost:4000
                """);

        YamlConfigLoader loader = new YamlConfigLoader(yamlFile.toString());
        Map<String, String> config = loader.load();

        assertEquals("jdbc:mysql://localhost:3306/test", config.get("database.url"));
        assertEquals("admin", config.get("database.username"));
        assertEquals("2", config.get("database.pool.minIdle"));
        assertEquals("10", config.get("database.pool.maxPoolSize"));
        assertEquals("http://localhost:4000", config.get("auth.gateway-host"));
    }

    @Test
    void testAppIdAndSubId() {
        ConfigSource source = of("test", Map.of());
        ConfigManager.initialize("my-app", "my-instance", source);

        assertEquals("my-app", ConfigManager.getInstance().getAppId());
        assertEquals("my-instance", ConfigManager.getInstance().getAppSubId());
    }

    @Test
    void testNotInitialized() {
        assertThrows(IllegalStateException.class, ConfigManager::getInstance);
    }
}
