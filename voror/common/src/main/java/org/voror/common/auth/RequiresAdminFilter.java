package org.voror.common.auth;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.ext.Provider;

import java.lang.reflect.Method;

@Provider
public class RequiresAdminFilter implements ContainerRequestFilter {

    @Context
    ResourceInfo resourceInfo;

    @Context
    SecurityContext securityContext;

    @Override
    public void filter(ContainerRequestContext requestContext) {
        Method method = resourceInfo.getResourceMethod();
        RequiresAdmin annotation = method.getAnnotation(RequiresAdmin.class);

        if (annotation != null) {
            String[] roles = annotation.value();
            boolean authorized = false;
            for (String role : roles) {
                if (securityContext != null && securityContext.isUserInRole(role)) {
                    authorized = true;
                    break;
                }
            }
            if (!authorized) {
                requestContext.abortWith(
                    Response.status(Response.Status.FORBIDDEN)
                        .entity("Admin access required").build());
            }
        }
    }
}
