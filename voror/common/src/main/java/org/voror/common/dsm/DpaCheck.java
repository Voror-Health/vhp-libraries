package org.voror.common.dsm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.voror.common.auth.CasdoorSessionManager;
import org.voror.common.util.ExpiringCache;

import javax.net.ssl.SSLContext;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public class DpaCheck {

    private static final Logger log = LoggerFactory.getLogger(DpaCheck.class);

    private static volatile DpaCheck instance;

    private final HttpClient httpClient;
    private final CasdoorSessionManager sessionManager;
    private final String dataStewardBaseUrl;

    private final ExpiringCache<String, Boolean> dpaCache =
            new ExpiringCache<>(ExpiringCache.Duration.FiveMinutes);

    public DpaCheck(CasdoorSessionManager sessionManager, String dataStewardBaseUrl) {
        this(sessionManager, dataStewardBaseUrl, (SSLContext) null);
    }

    public DpaCheck(CasdoorSessionManager sessionManager, String dataStewardBaseUrl, SSLContext sslContext) {
        this(sessionManager, dataStewardBaseUrl, buildHttpClient(sslContext));
    }

    private static HttpClient buildHttpClient(SSLContext sslContext) {
        HttpClient.Builder builder = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(java.net.http.HttpClient.Redirect.NORMAL);
        if (sslContext != null) {
            builder.sslContext(sslContext);
        }
        return builder.build();
    }

    public static DpaCheck forTest(CasdoorSessionManager sessionManager, String dataStewardBaseUrl, HttpClient httpClient) {
        return new DpaCheck(sessionManager, dataStewardBaseUrl, httpClient);
    }

    private DpaCheck(CasdoorSessionManager sessionManager, String dataStewardBaseUrl, HttpClient httpClient) {
        this.sessionManager = sessionManager;
        String baseUrl = dataStewardBaseUrl.endsWith("/") ? dataStewardBaseUrl : dataStewardBaseUrl + "/";
        this.dataStewardBaseUrl = baseUrl;
        this.httpClient = httpClient;
    }

    public static void initialize(CasdoorSessionManager sessionManager, String dataStewardBaseUrl) {
        initialize(sessionManager, dataStewardBaseUrl, (SSLContext) null);
    }

    public static void initialize(CasdoorSessionManager sessionManager, String dataStewardBaseUrl, SSLContext sslContext) {
        if (instance != null) {
            log.warn("DpaCheck already initialized, replacing existing instance");
        }
        instance = new DpaCheck(sessionManager, dataStewardBaseUrl, sslContext);
        log.info("DpaCheck initialized with DataSteward API URL: {}", dataStewardBaseUrl);
    }

    public static void initializeForTest(DpaCheck testInstance) {
        instance = testInstance;
    }

    public static void shutdown() {
        instance = null;
    }

    public static boolean isInitialized() {
        return instance != null;
    }

    public static boolean doesOrganisationHaveDPA(String orgIdentifier) {
        if (instance == null) {
            log.error("DpaCheck not initialized. DPA check for {} will fail.", orgIdentifier);
            return false;
        }
        try {
            return instance.checkDpa(orgIdentifier, true);
        } catch (Exception e) {
            log.error("DPA check failed for: {}", orgIdentifier, e);
            return false;
        }
    }

    public static boolean doesOrganisationHaveDPAOrThrow(String orgIdentifier) throws Exception {
        if (instance == null) {
            throw new IllegalStateException("DpaCheck not initialized. Cannot verify DPA for " + orgIdentifier);
        }
        return instance.checkDpa(orgIdentifier, false);
    }

    public static void clearCache() {
        if (instance != null) {
            instance.dpaCache.clear();
            log.info("DPA cache cleared");
        }
    }

    private String normaliseOrgIdentifier(String orgIdentifier) {
        String normalised = orgIdentifier.replaceAll("[{}]", "");
        int underscore = normalised.indexOf('_');
        if (underscore != -1) {
            normalised = normalised.substring(0, underscore);
        }
        return normalised;
    }

    private boolean checkDpa(String orgIdentifier, boolean failClosed) throws Exception {
        String normalised = normaliseOrgIdentifier(orgIdentifier);
        Boolean cached = dpaCache.get(normalised);
        if (cached != null) {
            log.trace("DPA cache hit for: {} (normalised: {})", orgIdentifier, normalised);
            return cached;
        }

        log.debug("Checking DPA status for organisation identifier: {} (normalised: {})",
                orgIdentifier, normalised);

        String accessToken;
        try {
            accessToken = sessionManager.getAccessToken();
        } catch (Exception e) {
            log.error("Failed to get access token for DPA check: {}", e.getMessage());
            if (failClosed) {
                return false;
            }
            throw new Exception("DPA check failed: unable to get access token", e);
        }

        String url = dataStewardBaseUrl.endsWith("/")
                ? dataStewardBaseUrl + "hasDPA"
                : dataStewardBaseUrl + "/hasDPA";
        url += "?organisationId=" + java.net.URLEncoder.encode(normalised, StandardCharsets.UTF_8);
        log.info("DPA check URL: {}", url);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + accessToken)
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() == 200) {
            boolean hasDpa = Boolean.parseBoolean(response.body().trim());
            dpaCache.put(normalised, hasDpa);
            log.info("DPA check for {} (normalised: {}) -> {}", orgIdentifier, normalised, hasDpa);
            return hasDpa;
        }

        log.warn("DPA check returned {}: {}", response.statusCode(), response.body());
        if (failClosed) {
            return false;
        }
        throw new Exception("DPA check failed with status " + response.statusCode() + ": " + response.body());
    }
}
