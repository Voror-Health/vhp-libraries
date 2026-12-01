package org.voror.auth.casdoor;

import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Starts the valve inside a real Tomcat context, to prove it sees the webapp's own web.xml context-params.
 *
 * <p>On demo3 (2026-11) every webapp logged "using default app_id=vhp-api" and ignored its own
 * {@code app_id}, {@code required_roles} and {@code protected_paths}: the valve read them from the
 * ServletContext, which Tomcat only fills in after the valves have started.</p>
 */
class CasdoorAuthenticatorValveContextParamTest {

    private static final String AUTH_ROW = "{\"casdoor-endpoint\":\"http://127.0.0.1:1\",\"org-name\":\"voror\","
        + "\"app-name\":\"test\",\"client-id\":\"id\",\"client-secret\":\"secret\"}";

    @TempDir
    Path tempDir;

    private Tomcat tomcat;

    /** The real valve, with the config database replaced by a map of app_id to config rows. */
    static class TestValve extends CasdoorAuthenticatorValve {
        final Map<String, Map<String, String>> configByAppId;
        final List<String> appIdsLoaded = new ArrayList<>();
        String servletContextValueAtStart;

        TestValve(Map<String, Map<String, String>> configByAppId) {
            this.configByAppId = configByAppId;
        }

        @Override
        Map<String, String> loadConfigFromDb(String appId) {
            if (appIdsLoaded.isEmpty()) {
                servletContextValueAtStart = ((Context) getContainer()).getServletContext().getInitParameter("app_id");
            }
            appIdsLoaded.add(appId);
            return configByAppId.getOrDefault(appId, Map.of());
        }
    }

    @AfterEach
    void stopTomcat() throws Exception {
        if (tomcat != null) {
            tomcat.stop();
            tomcat.destroy();
        }
    }

    private Context deploy(String contextParams, TestValve valve) throws Exception {
        Path webapp = Files.createDirectories(tempDir.resolve("webapp"));
        Files.createDirectories(webapp.resolve("WEB-INF"));
        Files.writeString(webapp.resolve("WEB-INF/web.xml"),
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<web-app xmlns=\"https://jakarta.ee/xml/ns/jakartaee\" version=\"6.0\">\n"
                + contextParams
                + "</web-app>\n");

        tomcat = new Tomcat();
        tomcat.setBaseDir(tempDir.resolve("base").toString());
        tomcat.setPort(0);
        tomcat.getConnector();
        Context ctx = tomcat.addWebapp("/app", webapp.toAbsolutePath().toString());
        ctx.getPipeline().addValve(valve);
        tomcat.start();
        assertEquals("STARTED", ctx.getStateName(), "webapp failed to start - see log");
        return ctx;
    }

    private static String param(String name, String value) {
        return "  <context-param><param-name>" + name + "</param-name><param-value>" + value
            + "</param-value></context-param>\n";
    }

    @Test
    void usesTheWebappsOwnContextParams() throws Exception {
        TestValve valve = new TestValve(Map.of(
            "datasteward", Map.of("auth", AUTH_ROW),
            "vhp-api", Map.of("auth", AUTH_ROW)));

        deploy(param("app_id", "datasteward")
            + param("required_roles", "vhp_service, datasteward_admin")
            + param("protected_paths", "/api/,/machine-api/,/reports/"), valve);

        System.out.println("ServletContext.getInitParameter(\"app_id\") at valve start = "
            + valve.servletContextValueAtStart);
        assertEquals(List.of("datasteward"), valve.appIdsLoaded);
        assertEquals(Set.of("vhp_service", "datasteward_admin"), valve.requiredApiRoles());
        assertEquals(Set.of("/api/", "/machine-api/", "/reports/"), valve.protectedPathPrefixes());
    }

    @Test
    void defaultsApplyWhenTheWebappSetsNothing() throws Exception {
        TestValve valve = new TestValve(Map.of("vhp-api", Map.of("auth", AUTH_ROW)));

        deploy("", valve);

        assertEquals(List.of("vhp-api"), valve.appIdsLoaded);
        assertEquals(Set.of("vhp_service", "vhp_ui_user", "vhp_ui_admin", "demo-site-ui"), valve.requiredApiRoles());
        assertEquals(Set.of("/api/", "/machine-api/"), valve.protectedPathPrefixes());
    }

    @Test
    void fallsBackToTheDefaultAuthRowWhenTheWebappHasNone() throws Exception {
        TestValve valve = new TestValve(Map.of("vhp-api", Map.of("auth", AUTH_ROW)));

        deploy(param("app_id", "information-model") + param("required_roles", "vhp_ui_user"), valve);

        assertEquals(List.of("information-model", "vhp-api"), valve.appIdsLoaded);
        assertEquals(Set.of("vhp_ui_user"), valve.requiredApiRoles());
    }
}
