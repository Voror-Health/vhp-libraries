package org.voror.common.auth;

import jakarta.ws.rs.core.SecurityContext;

import java.util.UUID;

public final class SecurityUtils {

    private SecurityUtils() {}

    public static String getCurrentUserId(SecurityContext sc) {
        if (sc == null || sc.getUserPrincipal() == null) return null;
        return sc.getUserPrincipal().getName();
    }

    public static UUID getCurrentUserIdAsUuid(SecurityContext sc) throws Exception {
        String id = getCurrentUserId(sc);
        if (id == null) throw new Exception("No user ID in security context");
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            return UUID.randomUUID();
        }
    }

    public static UUID getOrganisationUuid(SecurityContext sc) throws Exception {
        String orgId = getPropertyFromSecurityContext(sc, "organisation_uuid");
        if (orgId == null || orgId.isEmpty()) return UUID.randomUUID();
        try {
            return UUID.fromString(orgId);
        } catch (IllegalArgumentException e) {
            return UUID.randomUUID();
        }
    }

    public static boolean hasRole(SecurityContext sc, String role) {
        if (sc == null) return false;
        return sc.isUserInRole(role);
    }

    private static String getPropertyFromSecurityContext(SecurityContext sc, String property) {
        // In a real implementation, this would extract from JWT token claims
        return null;
    }

    public static UserRepresentation getCurrentUser(SecurityContext sc) {
        UserRepresentation u = new UserRepresentation();
        u.setId(getCurrentUserId(sc));
        return u;
    }

    public static Object getKeycloakSecurityContext(SecurityContext sc) {
        return sc;
    }
}
