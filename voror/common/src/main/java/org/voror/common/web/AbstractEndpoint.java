package org.voror.common.web;

import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.SecurityContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.voror.common.auth.SecurityUtils;

import java.util.UUID;

public abstract class AbstractEndpoint {

    @Context
    protected SecurityContext securityContext;

    protected Logger getLogger() {
        return LoggerFactory.getLogger(getClass());
    }

    public void setLogbackMarkers(SecurityContext sc) {
        try {
            String userId = SecurityUtils.getCurrentUserId(sc);
            if (userId != null) MDC.put("userId", userId);
        } catch (Exception e) {
            // ignore
        }
    }

    public void setLogbackMarkers(String userId, String... keyValues) {
        if (userId != null) MDC.put("userId", userId);
        for (int i = 0; i < keyValues.length; i += 2) {
            if (i + 1 < keyValues.length) {
                MDC.put(keyValues[i], keyValues[i + 1]);
            }
        }
    }

    public static void clearLogbackMarkers() {
        MDC.clear();
    }

    protected UUID getOrganisationUuidFromToken(SecurityContext sc) throws Exception {
        return SecurityUtils.getOrganisationUuid(sc);
    }
}
