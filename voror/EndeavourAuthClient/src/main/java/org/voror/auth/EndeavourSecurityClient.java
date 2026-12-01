package org.voror.auth;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyStore;
import java.time.Duration;
import java.util.Map;

public class EndeavourSecurityClient {

    private static final Logger log = LoggerFactory.getLogger(EndeavourSecurityClient.class);

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String gatewayHost;
    private final String application;

    public EndeavourSecurityClient(AuthConfig config) {
        this.gatewayHost = stripTrailingSlash(config.gatewayHost());
        this.application = config.application();

        HttpClient.Builder builder = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NEVER);

        if (!config.truststorePath().isEmpty()) {
            builder.sslContext(buildSslContext(config.truststorePath(), config.truststorePassword()));
        }

        this.httpClient = builder.build();
        this.objectMapper = new ObjectMapper();
    }

    public TokenResponse machineLogin(String clientId, String clientSecret) throws AuthException {
        String url = String.format("%s/api/%s/authn/machineLogin?clientId=%s&clientSecret=%s",
                gatewayHost, application,
                encode(clientId), encode(clientSecret));

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(30))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 401) {
                throw new AuthException(AuthException.ErrorCode.INVALID_CREDENTIALS,
                        "Invalid client credentials: " + response.body());
            }
            if (response.statusCode() == 503) {
                throw new AuthException(AuthException.ErrorCode.GATEWAY_UNREACHABLE,
                        "Identity provider unreachable: " + response.body());
            }
            if (response.statusCode() != 200) {
                throw new AuthException(AuthException.ErrorCode.UNKNOWN,
                        "Unexpected status " + response.statusCode() + ": " + response.body());
            }

            return parseTokenResponse(response.body());
        } catch (AuthException e) {
            throw e;
        } catch (Exception e) {
            throw new AuthException(AuthException.ErrorCode.GATEWAY_UNREACHABLE,
                    "Failed to connect to auth gateway", e);
        }
    }

    public boolean introspect(String sessionId) throws AuthException {
        String url = String.format("%s/api/%s/authn/introspect?sessionId=%s",
                gatewayHost, application, encode(sessionId));

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 403) {
                return false;
            }
            if (response.statusCode() != 200) {
                throw new AuthException(AuthException.ErrorCode.UNKNOWN,
                        "Introspect failed with status " + response.statusCode());
            }

            return Boolean.parseBoolean(response.body().trim());
        } catch (AuthException e) {
            throw e;
        } catch (Exception e) {
            throw new AuthException(AuthException.ErrorCode.GATEWAY_UNREACHABLE,
                    "Failed to introspect session", e);
        }
    }

    public UserInfo getUser(String sessionId) throws AuthException {
        String url = String.format("%s/api/%s/authn/getUser?sessionId=%s",
                gatewayHost, application, encode(sessionId));

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                throw new AuthException(AuthException.ErrorCode.SESSION_EXPIRED,
                        "Failed to get user: " + response.body());
            }

            return objectMapper.readValue(response.body(), UserInfo.class);
        } catch (AuthException e) {
            throw e;
        } catch (Exception e) {
            throw new AuthException(AuthException.ErrorCode.GATEWAY_UNREACHABLE,
                    "Failed to get user info", e);
        }
    }

    public void logout(String sessionId) throws AuthException {
        String url = String.format("%s/api/%s/authn/logout?sessionId=%s",
                gatewayHost, application, encode(sessionId));

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();

            httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            log.warn("Logout failed (non-critical)", e);
        }
    }

    private TokenResponse parseTokenResponse(String json) throws AuthException {
        try {
            Map<String, Object> map = objectMapper.readValue(json, new TypeReference<>() {});
            String sessionId = (String) map.get("sessionId");
            Map<String, Object> userMap = (Map<String, Object>) map.get("user");

            UserInfo user = new UserInfo(
                    (String) userMap.get("id"),
                    (String) userMap.get("username"),
                    (String) userMap.get("displayName"),
                    (String) userMap.get("email"),
                    objectMapper.convertValue(userMap.get("roles"), new TypeReference<java.util.List<String>>() {}),
                    objectMapper.convertValue(userMap.get("groups"), new TypeReference<java.util.List<String>>() {})
            );
            return new TokenResponse(sessionId, user);
        } catch (Exception e) {
            throw new AuthException(AuthException.ErrorCode.CONFIGURATION_ERROR,
                    "Failed to parse auth response: " + json, e);
        }
    }

    private String encode(String s) {
        try { return URLEncoder.encode(s, StandardCharsets.UTF_8); }
        catch (Exception e) { throw new IllegalArgumentException("Cannot encode", e); }
    }

    private SSLContext buildSslContext(String truststorePath, String truststorePassword) {
        try {
            var ts = TrustManagerFactory.getInstance("PKIX");
            var keyStore = KeyStore.getInstance("JKS");
            try (var is = Files.newInputStream(java.nio.file.Path.of(truststorePath))) {
                keyStore.load(is, truststorePassword != null ? truststorePassword.toCharArray() : null);
            }
            ts.init(keyStore);
            var ctx = SSLContext.getInstance("TLS");
            ctx.init(null, ts.getTrustManagers(), null);
            return ctx;
        } catch (Exception e) {
            throw new RuntimeException("Failed to build SSL context", e);
        }
    }

    private static String stripTrailingSlash(String s) {
        if (s != null && s.endsWith("/")) {
            return s.substring(0, s.length() - 1);
        }
        return s != null ? s : "";
    }
}
