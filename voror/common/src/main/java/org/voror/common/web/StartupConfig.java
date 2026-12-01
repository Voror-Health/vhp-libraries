package org.voror.common.web;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.voror.common.auth.CasdoorAuthConfig;
import org.voror.common.auth.CasdoorSessionManager;
import org.voror.common.auth.RetryPolicy;
import org.voror.common.config.ConfigManager;
import org.voror.common.config.DbConfigLoader;
import org.voror.common.db.DataSourceManager;
import org.voror.common.dsm.DsmConfig;
import org.voror.common.dsm.DsmConnectionManager;
import org.voror.common.dsm.DpaCheck;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.nio.file.Files;
import java.security.KeyStore;

@WebListener
public class StartupConfig implements ServletContextListener {

    private static final Logger log = LoggerFactory.getLogger(StartupConfig.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static volatile CasdoorSessionManager dpaSessionManager;

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        log.info("StartupConfig: initializing application context");

        String appId = sce.getServletContext().getInitParameter("app_id");

        if (appId == null) appId = "vhp-api";

        try {
            ConfigManager.initialize(appId, "default",
                new DbConfigLoader(appId));
            log.info("ConfigManager initialized for app={}", appId);

            initializeDatabasePools();
        } catch (Exception e) {
            log.error("Failed to initialize ConfigManager", e);
            throw new RuntimeException("ConfigManager initialization failed", e);
        }
    }

    private void initializeDatabasePools() {
        try {
            // Initialize audit pool from db_audit config (global scope)
            JsonNode auditNode = ConfigManager.getInstance().getPropertyAsJson("db_audit");
            if (auditNode != null && auditNode.has("url")) {
                String jdbcUrl = auditNode.get("url").asText();
                String username = auditNode.has("username") ? auditNode.get("username").asText() : null;
                String password = auditNode.has("password") ? auditNode.get("password").asText() : null;
                if ((username == null || password == null) && (auditNode.has("credentials") || auditNode.has("nested_config"))) {
                    String credKey = auditNode.has("credentials") ? auditNode.get("credentials").asText() : auditNode.get("nested_config").asText();
                    JsonNode creds = ConfigManager.getInstance().getPropertyAsJson(credKey);
                    if (creds != null) {
                        username = creds.has("username") ? creds.get("username").asText() : username;
                        password = creds.has("password") ? creds.get("password").asText() : password;
                    }
                }
                DataSourceManager.initialize("audit", jdbcUrl, username, password, 5, 20);
                log.info("Audit database pool initialized");
            } else {
                log.warn("No 'db_audit' config found, audit DB pool not initialized");
            }
        } catch (Exception e) {
            log.error("Failed to initialize audit database pool", e);
        }

        try {
            // Initialize admin pool from db_admin config (global scope)
            JsonNode adminNode = ConfigManager.getInstance().getPropertyAsJson("db_admin");
            if (adminNode != null && adminNode.has("url")) {
                String jdbcUrl = adminNode.get("url").asText();
                String username = adminNode.has("username") ? adminNode.get("username").asText() : null;
                String password = adminNode.has("password") ? adminNode.get("password").asText() : null;
                if ((username == null || password == null) && (adminNode.has("credentials") || adminNode.has("nested_config"))) {
                    String credKey = adminNode.has("credentials") ? adminNode.get("credentials").asText() : adminNode.get("nested_config").asText();
                    JsonNode creds = ConfigManager.getInstance().getPropertyAsJson(credKey);
                    if (creds != null) {
                        username = creds.has("username") ? creds.get("username").asText() : username;
                        password = creds.has("password") ? creds.get("password").asText() : password;
                    }
                }
                DataSourceManager.initialize("admin", jdbcUrl, username, password, 5, 20);
                log.info("Admin database pool initialized");
            } else {
                log.warn("No 'db_admin' config found, admin DB pool not initialized");
            }
        } catch (Exception e) {
            log.error("Failed to initialize admin database pool", e);
        }

        try {
            // Initialize reference pool from db_reference config (global scope)
            JsonNode refNode = ConfigManager.getInstance().getPropertyAsJson("db_reference");
            if (refNode != null && refNode.has("url")) {
                String jdbcUrl = refNode.get("url").asText();
                String username = refNode.has("username") ? refNode.get("username").asText() : null;
                String password = refNode.has("password") ? refNode.get("password").asText() : null;
                if ((username == null || password == null) && (refNode.has("credentials") || refNode.has("nested_config"))) {
                    String credKey = refNode.has("credentials") ? refNode.get("credentials").asText() : refNode.get("nested_config").asText();
                    JsonNode creds = ConfigManager.getInstance().getPropertyAsJson(credKey);
                    if (creds != null) {
                        username = creds.has("username") ? creds.get("username").asText() : username;
                        password = creds.has("password") ? creds.get("password").asText() : password;
                    }
                }
                DataSourceManager.initialize("reference", jdbcUrl, username, password, 5, 20);
                log.info("Reference database pool initialized");
            } else {
                log.warn("No 'db_reference' config found, reference DB pool not initialized");
            }
        } catch (Exception e) {
            log.error("Failed to initialize reference database pool", e);
        }

        try {
            // Initialize DSM pool from db_data_sharing_manager config (global scope)
            DsmConfig dsmConfig = DsmConfig.loadFromConfig();
            DsmConnectionManager.initialize(dsmConfig);
            log.info("DSM database pool initialized");
        } catch (Exception e) {
            log.error("Failed to initialize DSM database pool", e);
        }

        // Initialize DpaCheck for API-based DPA checks (replaces direct DB checks)
        try {
            initializeDpaCheck();
        } catch (Exception e) {
            log.error("Failed to initialize DpaCheck", e);
        }
    }

    private void initializeDpaCheck() throws Exception {
        JsonNode dsNode = ConfigManager.getInstance().getPropertyAsJson("datasteward");
        if (dsNode == null || !dsNode.has("api_url")) {
            log.warn("No 'datasteward' config found with api_url, DpaCheck not initialized");
            return;
        }
        String apiUrl = dsNode.get("api_url").asText();

        JsonNode authNode = ConfigManager.getInstance().getPropertyAsJson("auth");
        if (authNode == null) {
            log.warn("No 'auth' config found, DpaCheck not initialized");
            return;
        }

        String truststorePath = authNode.path("tls").path("truststore-path").asText("");
        String truststorePassword = authNode.path("tls").path("truststore-password").asText("");

        CasdoorAuthConfig authConfig = new CasdoorAuthConfig(
                authNode.get("casdoor-endpoint").asText(),
                authNode.get("org-name").asText(),
                authNode.get("app-name").asText(),
                authNode.path("client-id").asText(""),
                authNode.path("client-secret").asText(""),
                authNode.path("username").asText(""),
                authNode.path("password").asText(""),
                truststorePath,
                truststorePassword,
                RetryPolicy.defaults()
        );

        CasdoorSessionManager sessionManager = new CasdoorSessionManager(authConfig);
        sessionManager.start();
        dpaSessionManager = sessionManager;

        SSLContext sslContext = buildSslContext(truststorePath, truststorePassword);
        DpaCheck.initialize(sessionManager, apiUrl, sslContext);
        log.info("DpaCheck initialized with DataSteward API URL: {}", apiUrl);
    }

    private SSLContext buildSslContext(String truststorePath, String truststorePassword) {
        if (truststorePath == null || truststorePath.isEmpty()) {
            return null;
        }
        try {
            KeyStore keyStore = KeyStore.getInstance("JKS");
            try (var is = Files.newInputStream(java.nio.file.Path.of(truststorePath))) {
                keyStore.load(is, truststorePassword != null ? truststorePassword.toCharArray() : null);
            }
            TrustManagerFactory tmf = TrustManagerFactory.getInstance("PKIX");
            tmf.init(keyStore);
            SSLContext ctx = SSLContext.getInstance("TLS");
            ctx.init(null, tmf.getTrustManagers(), null);
            return ctx;
        } catch (Exception e) {
            log.warn("Failed to build SSL context from truststore {}: {}", truststorePath, e.getMessage());
            return null;
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        log.info("Application context destroyed");
        if (dpaSessionManager != null) {
            dpaSessionManager.stop();
        }
        DpaCheck.shutdown();
        DataSourceManager.shutdown();
        DsmConnectionManager.shutdown();
    }
}
