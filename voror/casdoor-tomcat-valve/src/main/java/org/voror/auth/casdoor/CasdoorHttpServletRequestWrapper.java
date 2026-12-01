package org.voror.auth.casdoor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import java.security.Principal;

public class CasdoorHttpServletRequestWrapper extends HttpServletRequestWrapper {

    private final CasdoorPrincipal principal;

    public CasdoorHttpServletRequestWrapper(HttpServletRequest request, CasdoorPrincipal principal) {
        super(request);
        this.principal = principal;
    }

    @Override
    public Principal getUserPrincipal() { return principal; }

    @Override
    public String getRemoteUser() { return principal.getName(); }

    @Override
    public boolean isUserInRole(String role) { return principal.hasRole(role); }
}
