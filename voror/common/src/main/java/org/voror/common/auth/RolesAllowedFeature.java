package org.voror.common.auth;

import jakarta.annotation.security.RolesAllowed;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.ext.Provider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;

@Provider
public class RolesAllowedFeature implements ContainerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RolesAllowedFeature.class);

    @Context
    ResourceInfo resourceInfo;

    @Context
    SecurityContext securityContext;

    @Override
    public void filter(ContainerRequestContext requestContext) {
        Method method = resourceInfo.getResourceMethod();
        RolesAllowed rolesAllowed = method.getAnnotation(RolesAllowed.class);

        if (rolesAllowed == null) {
            rolesAllowed = resourceInfo.getResourceClass().getAnnotation(RolesAllowed.class);
        }

        if (rolesAllowed != null) {
            String[] roles = rolesAllowed.value();
            boolean authorized = false;
            for (String role : roles) {
                if (securityContext != null && securityContext.isUserInRole(role)) {
                    authorized = true;
                    break;
                }
            }
            if (!authorized) {
                String user = securityContext != null && securityContext.getUserPrincipal() != null
                        ? securityContext.getUserPrincipal().getName()
                        : "anonymous";
                log.warn("Unauthorized access attempt to {} {} — user={}, required roles={}",
                        requestContext.getMethod(),
                        requestContext.getUriInfo().getPath(),
                        user,
                        java.util.Arrays.toString(roles));
                requestContext.abortWith(
                    Response.status(Response.Status.FORBIDDEN)
                        .entity("Access denied. Required role: " + java.util.Arrays.toString(roles))
                        .build());
            }
        }
    }
}
