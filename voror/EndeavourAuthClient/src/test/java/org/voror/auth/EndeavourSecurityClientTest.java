package org.voror.auth;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.junit.jupiter.api.Assertions.*;

class EndeavourSecurityClientTest {

    private WireMockServer wireMock;
    private EndeavourSecurityClient client;

    @BeforeEach
    void setUp() {
        wireMock = new WireMockServer(18080);
        wireMock.start();
        configureFor("localhost", 18080);

        AuthConfig config = new AuthConfig(
                "http://localhost:18080", "testapp", "test-client", "test-secret");
        client = new EndeavourSecurityClient(config);
    }

    @AfterEach
    void tearDown() {
        wireMock.stop();
    }

    @Test
    void machineLogin_success() throws AuthException {
        wireMock.stubFor(get(urlPathEqualTo("/api/testapp/authn/machineLogin"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {
                                  "sessionId": "test-session-123",
                                  "user": {
                                    "id": "user-1",
                                    "username": "test-machine",
                                    "displayName": "Test Machine",
                                    "email": "test@test.com",
                                    "roles": ["SERVICE"],
                                    "groups": []
                                  }
                                }
                                """)));

        TokenResponse response = client.machineLogin("test-client", "test-secret");

        assertEquals("test-session-123", response.sessionId());
        assertEquals("test-machine", response.user().username());
    }

    @Test
    void machineLogin_invalidCredentials() {
        wireMock.stubFor(get(urlPathEqualTo("/api/testapp/authn/machineLogin"))
                .willReturn(aResponse().withStatus(401).withBody("Invalid credentials")));

        AuthException ex = assertThrows(AuthException.class,
                () -> client.machineLogin("wrong", "wrong"));
        assertEquals(AuthException.ErrorCode.INVALID_CREDENTIALS, ex.getErrorCode());
    }

    @Test
    void machineLogin_gatewayUnreachable() {
        wireMock.stubFor(get(urlPathEqualTo("/api/testapp/authn/machineLogin"))
                .willReturn(aResponse().withStatus(503).withBody("Service unavailable")));

        AuthException ex = assertThrows(AuthException.class,
                () -> client.machineLogin("test-client", "test-secret"));
        assertEquals(AuthException.ErrorCode.GATEWAY_UNREACHABLE, ex.getErrorCode());
    }

    @Test
    void introspect_valid() throws AuthException {
        wireMock.stubFor(get(urlPathEqualTo("/api/testapp/authn/introspect"))
                .withQueryParam("sessionId", equalTo("valid-session"))
                .willReturn(aResponse().withStatus(200).withBody("true")));

        assertTrue(client.introspect("valid-session"));
    }

    @Test
    void introspect_expired() throws AuthException {
        wireMock.stubFor(get(urlPathEqualTo("/api/testapp/authn/introspect"))
                .withQueryParam("sessionId", equalTo("expired-session"))
                .willReturn(aResponse().withStatus(200).withBody("false")));

        assertFalse(client.introspect("expired-session"));
    }

    @Test
    void introspect_notFound() throws AuthException {
        wireMock.stubFor(get(urlPathEqualTo("/api/testapp/authn/introspect"))
                .willReturn(aResponse().withStatus(403)));

        assertFalse(client.introspect("nonexistent"));
    }
}
