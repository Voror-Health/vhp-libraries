package org.voror.common.auth;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyStore;
import java.time.Duration;
import java.util.Base64;
import java.util.Collections;
import java.util.Map;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CasdoorClient {

    private static final Logger log = LoggerFactory.getLogger(CasdoorClient.class);

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String casdoorEndpoint;
    private final String clientId;
    private final String clientSecret;

    public CasdoorClient(CasdoorAuthConfig config) {
        this.casdoorEndpoint = stripTrailingSlash(config.casdoorEndpoint());
        this.clientId = config.clientId();
        this.clientSecret = config.clientSecret();

        HttpClient.Builder builder = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER);

        if (!config.truststorePath().isEmpty()) {
            builder.sslContext(buildSslContext(config.truststorePath(), config.truststorePassword()));
        }

        this.httpClient = builder.build();
        this.objectMapper = new ObjectMapper();
    }

    public OAuthToken acquireToken(String clientId, String clientSecret) throws AuthException {
        String url = String.format(
            "%s/api/login/oauth/access_token?grant_type=client_credentials&client_id=%s&client_secret=%s",
            casdoorEndpoint,
            clientId,
            clientSecret
        );
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .POST(HttpRequest.BodyPublishers.ofString(""))
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 401) {
                throw new AuthException(AuthException.ErrorCode.INVALID_CREDENTIALS,
                    "Invalid client credentials: " + response.body());
            }
            if (response.statusCode() == 503) {
                throw new AuthException(AuthException.ErrorCode.CASDOOR_UNREACHABLE,
                    "Casdoor unreachable: " + response.body());
            }
            if (response.statusCode() != 200) {
                throw new AuthException(AuthException.ErrorCode.UNKNOWN,
                    "Unexpected status " + response.statusCode() + ": " + response.body());
            }

            return parseOAuthToken(response.body());
        } catch (AuthException e) {
            throw e;
        } catch (Exception e) {
            throw new AuthException(AuthException.ErrorCode.CASDOOR_UNREACHABLE,
                "Failed to connect to Casdoor", e);
        }
    }

    public OAuthToken passwordGrant(String username, String password, String clientId, String clientSecret)
        throws AuthException {
        String url = casdoorEndpoint + "/api/login/oauth/access_token";

        try {
            String body = String.format(
                "grant_type=password&username=%s&password=%s&client_id=%s&client_secret=%s",
                encode(username),
                encode(password),
                encode(clientId),
                encode(clientSecret)
            );

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 401) {
                throw new AuthException(AuthException.ErrorCode.INVALID_CREDENTIALS,
                    "Invalid user credentials: " + response.body());
            }
            if (response.statusCode() == 503) {
                throw new AuthException(AuthException.ErrorCode.CASDOOR_UNREACHABLE,
                    "Casdoor unreachable: " + response.body());
            }
            if (response.statusCode() != 200) {
                throw new AuthException(AuthException.ErrorCode.UNKNOWN,
                    "Unexpected status " + response.statusCode() + ": " + response.body());
            }

            return parseOAuthToken(response.body());
        } catch (AuthException e) {
            throw e;
        } catch (Exception e) {
            throw new AuthException(AuthException.ErrorCode.CASDOOR_UNREACHABLE,
                "Failed to connect to Casdoor", e);
        }
    }

    /**
     * OAuth authorization_code grant — exchanges a code obtained via the browser redirect
     * for tokens. Used server-side so the client secret never has to be sent to a public
     * (SPA) client; the browser only ever sees the resulting access/refresh tokens.
     */
    public OAuthToken exchangeAuthorizationCode(String code, String redirectUri, String clientId, String clientSecret)
        throws AuthException {
        String url = casdoorEndpoint + "/api/login/oauth/access_token";

        try {
            String body = String.format(
                "grant_type=authorization_code&code=%s&redirect_uri=%s&client_id=%s&client_secret=%s",
                encode(code),
                encode(redirectUri),
                encode(clientId),
                encode(clientSecret)
            );

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 401) {
                throw new AuthException(AuthException.ErrorCode.INVALID_CREDENTIALS,
                    "Invalid authorization code or client credentials: " + response.body());
            }
            if (response.statusCode() != 200) {
                throw new AuthException(AuthException.ErrorCode.UNKNOWN,
                    "Unexpected status " + response.statusCode() + ": " + response.body());
            }

            return parseOAuthToken(response.body());
        } catch (AuthException e) {
            throw e;
        } catch (Exception e) {
            throw new AuthException(AuthException.ErrorCode.CASDOOR_UNREACHABLE,
                "Failed to exchange authorization code", e);
        }
    }

    public OAuthToken refreshToken(String refreshToken, String clientId, String clientSecret)
        throws AuthException {
        String url = casdoorEndpoint + "/api/login/oauth/access_token";

        try {
            String body = String.format(
                "grant_type=refresh_token&refresh_token=%s&client_id=%s&client_secret=%s",
                encode(refreshToken),
                encode(clientId),
                encode(clientSecret)
            );

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                throw new AuthException(AuthException.ErrorCode.TOKEN_EXPIRED,
                    "Token refresh failed with status " + response.statusCode() + ": " + response.body());
            }

            return parseOAuthToken(response.body());
        } catch (AuthException e) {
            throw e;
        } catch (Exception e) {
            throw new AuthException(AuthException.ErrorCode.CASDOOR_UNREACHABLE,
                "Failed to refresh token", e);
        }
    }

    public boolean introspectToken(String accessToken) throws AuthException {
        String url = casdoorEndpoint + "/api/login/oauth/introspect";

        String credentials = clientId + ":" + clientSecret;
        String base64Creds = Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));

        try {
            String body = "token=" + accessToken + "&token_type_hint=access_token";

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Authorization", "Basic " + base64Creds)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 401 || response.statusCode() == 403) {
                return false;
            }
            if (response.statusCode() != 200) {
                throw new AuthException(AuthException.ErrorCode.UNKNOWN,
                    "Introspect failed with status " + response.statusCode());
            }

            Map<String, Object> result = objectMapper.readValue(response.body(), new TypeReference<>() {});
            return Boolean.TRUE.equals(result.get("active"));
        } catch (AuthException e) {
            throw e;
        } catch (Exception e) {
            throw new AuthException(AuthException.ErrorCode.CASDOOR_UNREACHABLE,
                "Failed to introspect token", e);
        }
    }

    public UserInfo decodeJwtClaims(String accessToken) throws AuthException {
        try {
            String[] parts = accessToken.split("\\.");
            if (parts.length != 3) {
                throw new AuthException(AuthException.ErrorCode.CONFIGURATION_ERROR, "Invalid JWT format");
            }

            String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            Map<String, Object> claims = objectMapper.readValue(payload, new TypeReference<>() {});

            String id = (String) claims.get("id");
            String username = (String) claims.get("name");
            String displayName = (String) claims.get("displayName");
            String email = (String) claims.get("email");

            Object rawRoles = claims.get("roles");
            java.util.List<String> roles = extractRoles(rawRoles);

            @SuppressWarnings("unchecked")
            java.util.List<String> groups = (java.util.List<String>) claims.get("groups");
            if (groups == null) groups = Collections.emptyList();

            log.debug("Decoded JWT claims - user: {}, roles: {}", username, roles);

            return new UserInfo(id, username, displayName, email, roles, groups);
        } catch (AuthException e) {
            throw e;
        } catch (Exception e) {
            throw new AuthException(AuthException.ErrorCode.CONFIGURATION_ERROR,
                "Failed to decode JWT claims", e);
        }
    }

    private java.util.List<String> extractRoles(Object rawRoles) {
        if (rawRoles == null) return Collections.emptyList();

        if (rawRoles instanceof java.util.List) {
            @SuppressWarnings("unchecked")
            java.util.List<Object> list = (java.util.List<Object>) rawRoles;
            java.util.List<String> result = new java.util.ArrayList<>();
            for (Object item : list) {
                if (item instanceof String) {
                    result.add((String) item);
                } else if (item instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> map = (Map<String, Object>) item;
                    if (map.containsKey("name")) {
                        result.add((String) map.get("name"));
                    }
                }
            }
            return result;
        } else if (rawRoles instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> rolesMap = (Map<String, Object>) rawRoles;
            if (rolesMap.containsKey("name")) {
                return Collections.singletonList((String) rolesMap.get("name"));
            } else if (rolesMap.containsKey("names")) {
                @SuppressWarnings("unchecked")
                java.util.List<String> roleNames = (java.util.List<String>) rolesMap.get("names");
                return roleNames != null ? roleNames : Collections.emptyList();
            }
        }
        return Collections.emptyList();
    }

    public void revokeToken(String accessToken) {
        String url = casdoorEndpoint + "/api/sso-logout";

        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + accessToken)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

            httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            log.warn("Token revocation failed (non-critical)", e);
        }
    }

    private OAuthToken parseOAuthToken(String json) throws AuthException {
        try {
            Map<String, Object> map = objectMapper.readValue(json, new TypeReference<>() {});
            return new OAuthToken(
                (String) map.get("access_token"),
                (String) map.get("refresh_token"),
                map.get("expires_in") != null ? ((Number) map.get("expires_in")).intValue() : 0,
                (String) map.get("token_type")
            );
        } catch (Exception e) {
            throw new AuthException(AuthException.ErrorCode.CONFIGURATION_ERROR,
                "Failed to parse OAuth token response: " + json, e);
        }
    }

    private String encode(String s) {
        try {
            return URLEncoder.encode(s, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalArgumentException("Cannot encode", e);
        }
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
        if (s != null && s.endsWith("/")) return s.substring(0, s.length() - 1);
        return s != null ? s : "";
    }
}
