package org.voror.auth;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.junit.jupiter.api.Assertions.*;

class SessionManagerTest {

    private WireMockServer wireMock;
    private SessionManager manager;

    @BeforeEach
    void setUp() {
        wireMock = new WireMockServer(18081);
        wireMock.start();
        configureFor("localhost", 18081);

        AuthConfig config = new AuthConfig(
                "http://localhost:18081", "testapp", "test-client", "test-secret",
                1440, "", "", new RetryPolicy(2, 100, 500));
        manager = new SessionManager(config);
    }

    @AfterEach
    void tearDown() {
        wireMock.stop();
    }

    @Test
    void start_success() throws AuthException {
        stubMachineLogin("session-1");

        assertDoesNotThrow(() -> manager.start());
        assertEquals("session-1", manager.getSessionId());
    }

    @Test
    void start_retriesOnFailure() throws AuthException {
        wireMock.stubFor(get(urlPathEqualTo("/api/testapp/authn/machineLogin"))
                .inScenario("login")
                .willSetStateTo("failed")
                .willReturn(aResponse().withStatus(503)));

        wireMock.stubFor(get(urlPathEqualTo("/api/testapp/authn/machineLogin"))
                .inScenario("login")
                .whenScenarioStateIs("failed")
                .willSetStateTo("success")
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"sessionId":"session-2","user":{"id":"u1","username":"m","displayName":"m",
                                "email":"m@t.com","roles":[],"groups":[]}}
                                """)));

        assertDoesNotThrow(() -> manager.start());
        assertEquals("session-2", manager.getSessionId());
    }

    @Test
    void start_invalidCredentials_noRetry() throws AuthException {
        wireMock.stubFor(get(urlPathEqualTo("/api/testapp/authn/machineLogin"))
                .willReturn(aResponse().withStatus(401)));

        AuthException ex = assertThrows(AuthException.class, () -> manager.start());
        assertEquals(AuthException.ErrorCode.INVALID_CREDENTIALS, ex.getErrorCode());
    }

    @Test
    void refreshSession() throws AuthException {
        stubMachineLogin("session-1");
        manager.start();

        stubMachineLogin("session-2");
        manager.refreshSession();
        assertEquals("session-2", manager.getSessionId());
    }

    @Test
    void stop_logsOut() throws AuthException {
        stubMachineLogin("session-1");
        manager.start();

        wireMock.stubFor(get(urlPathEqualTo("/api/testapp/authn/logout"))
                .withQueryParam("sessionId", equalTo("session-1"))
                .willReturn(aResponse().withStatus(200)));

        manager.stop();
        wireMock.verify(getRequestedFor(urlPathEqualTo("/api/testapp/authn/logout")));
    }

    private void stubMachineLogin(String sessionId) {
        wireMock.stubFor(get(urlPathEqualTo("/api/testapp/authn/machineLogin"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"sessionId":"%s","user":{"id":"u1","username":"m","displayName":"m",
                                "email":"m@t.com","roles":[],"groups":[]}}
                                """.formatted(sessionId))));
    }
}
