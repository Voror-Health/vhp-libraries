package org.voror.auth.casdoor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.catalina.valves.ValveBase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.voror.auth.AuthConfig;
import org.voror.auth.EndeavourSecurityClient;
import org.voror.common.auth.CasdoorAuthConfig;
import org.voror.common.auth.CasdoorClient;
import org.voror.common.auth.RetryPolicy;
import org.voror.common.auth.UserInfo;
import org.voror.common.config.DbConfigLoader;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class CasdoorAuthenticatorValve extends ValveBase {

    private static final Logger log = LoggerFactory.getLogger(CasdoorAuthenticatorValve.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** Used when neither CASDOOR_APP_ID nor the webapp's app_id context-param is set. */
    static final String DEFAULT_APP_ID = "vhp-api";

    private CasdoorClient casdoorClient;
    private EndeavourSecurityClient gatewayClient;
    private Set<String> protectedPathPrefixes;
    private Set<String> requiredApiRoles;

    @Override
    protected void startInternal() {
        String appId = resolveAppId();

        Map<String, String> configMap = loadConfigFromDb(appId);
        if (!hasAuthEntry(configMap) && !DEFAULT_APP_ID.equals(appId)) {
            // Until the context-params were read correctly every webapp used the default app_id's auth
            // row, so deployments may only have that one. Keep them starting, but say so.
            log.warn("CasdoorAuthenticatorValve: no 'auth' config entry for app_id={}, falling back to the '{}' auth row."
                + " Add an 'auth' row for app_id={} to give this webapp its own Casdoor client.",
                appId, DEFAULT_APP_ID, appId);
            appId = DEFAULT_APP_ID;
            configMap = loadConfigFromDb(appId);
        }
        JsonNode auth = parseAuthBlock(configMap, appId);

        for (String key : new String[]{"casdoor-endpoint", "org-name", "app-name", "client-id", "client-secret"}) {
            if (auth.get(key) == null || auth.get(key).isNull()) {
                throw new IllegalStateException("Missing required auth config key: " + key);
            }
        }

        CasdoorAuthConfig casdoorConfig = new CasdoorAuthConfig(
            auth.get("casdoor-endpoint").asText(),
            auth.get("org-name").asText(),
            auth.get("app-name").asText(),
            auth.get("client-id").asText(),
            auth.get("client-secret").asText(),
            "",
            "",
            auth.path("tls").path("truststore-path").asText(""),
            auth.path("tls").path("truststore-password").asText(""),
            org.voror.common.auth.RetryPolicy.defaults()
        );

        casdoorClient = new CasdoorClient(casdoorConfig);
        log.info("CasdoorAuthenticatorValve initialized for endpoint={}", casdoorConfig.casdoorEndpoint());

        protectedPathPrefixes = resolveProtectedPaths();
        log.info("CasdoorAuthenticatorValve protected paths: {}", protectedPathPrefixes);

        requiredApiRoles = resolveRequiredRoles();
        log.info("CasdoorAuthenticatorValve required API roles: {}", requiredApiRoles);

        JsonNode gateway = auth.path("gateway");
        if (gateway != null && !gateway.isNull() && gateway.has("gateway-host") && gateway.has("application")) {
            String gatewayHost = gateway.get("gateway-host").asText();
            String application = gateway.get("application").asText();
            String gClientId = gateway.path("client-id").asText("");
            String gClientSecret = gateway.path("client-secret").asText("");
            String gTruststorePath = gateway.path("tls").path("truststore-path").asText("");
            String gTruststorePassword = gateway.path("tls").path("truststore-password").asText("");
            gatewayClient = new EndeavourSecurityClient(
                new AuthConfig(gatewayHost, application, gClientId, gClientSecret, 1440, gTruststorePath, gTruststorePassword, org.voror.auth.RetryPolicy.defaults())
            );
            log.info("CasdoorAuthenticatorValve gateway client initialized for host={}, application={}", gatewayHost, application);
        } else {
            log.info("CasdoorAuthenticatorValve: no gateway config found, X-Session-Id auth will not be available");
        }

        try {
            super.startInternal();
        } catch (org.apache.catalina.LifecycleException e) {
            throw new RuntimeException("Failed to start CasdoorAuthenticatorValve", e);
        }
    }

    private String resolveAppId() {
        // Prefer CASDOOR_APP_ID env var for backwards compatibility
        String envAppId = System.getenv("CASDOOR_APP_ID");
        if (envAppId != null && !envAppId.isEmpty()) {
            log.info("CasdoorAuthenticatorValve using CASDOOR_APP_ID={}", envAppId);
            return envAppId;
        }

        // Fall back to webapp context-param app_id
        String paramAppId = contextParam("app_id");
        if (paramAppId != null) {
            log.info("CasdoorAuthenticatorValve using webapp app_id={}", paramAppId);
            return paramAppId;
        }

        log.info("CasdoorAuthenticatorValve using default app_id={}", DEFAULT_APP_ID);
        return DEFAULT_APP_ID;
    }

    private Set<String> resolveProtectedPaths() {
        String param = contextParam("protected_paths");
        if (param != null) {
            Set<String> paths = splitParam(param);
            if (!paths.isEmpty()) {
                return paths;
            }
        }
        return Set.of("/api/", "/machine-api/");
    }

    private Set<String> resolveRequiredRoles() {
        String param = contextParam("required_roles");
        if (param != null) {
            Set<String> roles = splitParam(param);
            if (!roles.isEmpty()) {
                return roles;
            }
        }
        return Set.of("vhp_service", "vhp_ui_user", "vhp_ui_admin", "demo-site-ui");
    }

    private static Set<String> splitParam(String param) {
        return Arrays.stream(param.split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .collect(java.util.stream.Collectors.toSet());
    }

    /**
     * Reads a web.xml {@code <context-param>} of the webapp this valve belongs to.
     *
     * <p>A valve starts before Tomcat copies the context-params into the ServletContext, so
     * {@code ServletContext.getInitParameter} returns null here. {@code Context.findParameter} reads the
     * parameters as parsed from web.xml, which are already there. The ServletContext is still tried second,
     * for parameters that only exist there.</p>
     *
     * @return the trimmed value, or null if it isn't set or is blank
     */
    String contextParam(String name) {
        try {
            if (!(getContainer() instanceof org.apache.catalina.Context ctx)) {
                return null;
            }
            String value = ctx.findParameter(name);
            if (value == null || value.isBlank()) {
                jakarta.servlet.ServletContext servletCtx = ctx.getServletContext();
                value = servletCtx != null ? servletCtx.getInitParameter(name) : null;
            }
            return value == null || value.isBlank() ? null : value.trim();
        } catch (Exception e) {
            log.warn("Could not read {} from context params", name, e);
            return null;
        }
    }

    Set<String> protectedPathPrefixes() {
        return protectedPathPrefixes;
    }

    Set<String> requiredApiRoles() {
        return requiredApiRoles;
    }

    private static boolean hasAuthEntry(Map<String, String> configMap) {
        String authJson = configMap.get("auth");
        return authJson != null && !authJson.isEmpty();
    }

    /** Package-private so tests can supply config without a database. */
    Map<String, String> loadConfigFromDb(String appId) {
        String jdbcUrl = System.getenv("CONFIG_JDBC_URL");
        if (jdbcUrl == null || jdbcUrl.isEmpty()) {
            throw new IllegalStateException(
                "CONFIG_JDBC_URL must be set to read Casdoor config from database");
        }

        DbConfigLoader loader = new DbConfigLoader(appId);
        return loader.load();
    }

    private JsonNode parseAuthBlock(Map<String, String> configMap, String appId) {
        String authJson = configMap.get("auth");
        if (authJson == null || authJson.isEmpty()) {
            throw new IllegalStateException(
                "No 'auth' config entry found for app_id=" + appId);
        }
        try {
            return MAPPER.readTree(authJson);
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse auth config JSON", e);
        }
    }

    @Override
    public void invoke(Request request, Response response) throws java.io.IOException, jakarta.servlet.ServletException {
        try {
            HttpServletRequest httpRequest = request.getRequest();
            String authHeader = httpRequest.getHeader("Authorization");
            String sessionId = httpRequest.getHeader("X-Session-Id");

            String uri = httpRequest.getRequestURI();
            String ctx = httpRequest.getContextPath();
            String path = ctx != null && !ctx.isEmpty() ? uri.substring(ctx.length()) : uri;
            if (path.isEmpty()) path = "/";

            UserInfo userInfo = null;

            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                String accessToken = authHeader.substring(7);

                boolean valid;
                try {
                    valid = casdoorClient.introspectToken(accessToken);
                } catch (Exception e) {
                    log.error("Token introspection failed", e);
                    response.sendError(503, "Authentication service unavailable");
                    return;
                }

                if (!valid) {
                    response.sendError(401, "Invalid or expired token");
                    return;
                }

                try {
                    userInfo = casdoorClient.decodeJwtClaims(accessToken);
                } catch (Exception e) {
                    log.error("Failed to decode JWT claims", e);
                    response.sendError(500, "Failed to process authentication token");
                    return;
                }

            } else if (sessionId != null && !sessionId.isEmpty() && gatewayClient != null) {
                boolean valid;
                try {
                    valid = gatewayClient.introspect(sessionId);
                } catch (Exception e) {
                    log.error("Gateway session introspection failed", e);
                    response.sendError(503, "Authentication service unavailable");
                    return;
                }

                if (!valid) {
                    response.sendError(401, "Invalid or expired session");
                    return;
                }

                try {
                    org.voror.auth.UserInfo gwUser = gatewayClient.getUser(sessionId);
                    userInfo = new UserInfo(
                        gwUser.id(), gwUser.username(), gwUser.displayName(),
                        gwUser.email(), gwUser.roles(), gwUser.groups()
                    );
                } catch (Exception e) {
                    log.error("Failed to get user info from gateway", e);
                    response.sendError(500, "Failed to process authentication session");
                    return;
                }

            } else if (!isPublicPath(path)) {
                response.sendError(401, "Missing or invalid Authorization header");
                return;
            } else {
                getNext().invoke(request, response);
                return;
            }

            if (userInfo != null) {
                Set<String> roles = new HashSet<>(userInfo.roles());
                Set<String> groups = new HashSet<>(userInfo.groups());

                CasdoorPrincipal principal = new CasdoorPrincipal(
                    userInfo.username(), roles, groups,
                    userInfo.email(), userInfo.displayName(), httpRequest);

                CasdoorHttpServletRequestWrapper wrappedRequest =
                    new CasdoorHttpServletRequestWrapper(httpRequest, principal);

                request.setRequest(wrappedRequest);

                String appPath = ctx != null && !ctx.isEmpty() ? uri.substring(ctx.length()) : uri;
                boolean hasRequiredRole = principal.hasAnyRole(requiredApiRoles);
                boolean hasAdminRole = principal.hasRole("vhp_ui_admin");
                if (appPath.startsWith("/api/") || appPath.startsWith("/machine-api/")) {
                    if (!hasRequiredRole) {
                        log.warn("Role check failed: user={} lacks required role(s) {} for {}",
                            principal.getName(), requiredApiRoles, uri);
                        response.sendError(403, "Access denied: insufficient roles");
                        return;
                    }
                } else if (appPath.startsWith("/api/subscriber/")) {
                    if (!hasRequiredRole && !principal.hasRole("dev_test_api")) {
                        log.warn("Role check failed: user={} lacks required role(s) {} for {}",
                            principal.getName(), requiredApiRoles, uri);
                        response.sendError(403, "Access denied: insufficient roles");
                        return;
                    }
                } else if (appPath.startsWith("/api-docs/")) {
                    if (!hasAdminRole) {
                        log.warn("Role check failed: user={} lacks vhp_ui_admin role for {}",
                            principal.getName(), uri);
                        response.sendError(403, "Access denied: admin role required");
                        return;
                    }
                }
            }

            getNext().invoke(request, response);

        } catch (Exception e) {
            log.error("Casdoor valve error", e);
            try {
                response.sendError(500, "Authentication error");
            } catch (Exception ex) {
                log.error("Failed to send error response", ex);
            }
        }
    }

    protected boolean isPublicPath(String path) {
        for (String prefix : protectedPathPrefixes) {
            if (path.startsWith(prefix)) return false;
        }
        return true;
    }

    @Override
    protected void stopInternal() {
        casdoorClient = null;
        gatewayClient = null;
        log.info("CasdoorAuthenticatorValve destroyed");
        try {
            super.stopInternal();
        } catch (org.apache.catalina.LifecycleException e) {
            log.error("Failed to stop CasdoorAuthenticatorValve", e);
        }
    }
}
