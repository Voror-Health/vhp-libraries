package org.voror.auth.casdoor;

import jakarta.servlet.http.HttpServletRequest;
import java.io.Serializable;
import java.security.Principal;
import java.util.Collections;
import java.util.Set;

public class CasdoorPrincipal implements Principal, Serializable {

    private static final long serialVersionUID = 1L;

    private final String name;
    private final Set<String> roles;
    private final Set<String> groups;
    private final String email;
    private final String displayName;
    private final transient HttpServletRequest request;

    public CasdoorPrincipal(String name, Set<String> roles, Set<String> groups,
                             String email, String displayName, HttpServletRequest request) {
        this.name = name;
        this.roles = Collections.unmodifiableSet(roles != null ? roles : Collections.emptySet());
        this.groups = Collections.unmodifiableSet(groups != null ? groups : Collections.emptySet());
        this.email = email;
        this.displayName = displayName;
        this.request = request;
    }

    @Override
    public String getName() { return name; }

    public Set<String> getRoles() { return roles; }
    public Set<String> getGroups() { return groups; }
    public String getEmail() { return email; }
    public String getDisplayName() { return displayName; }

    public HttpServletRequest getRequest() { return request; }

    public boolean hasRole(String role) { return roles.contains(role); }

    public boolean hasAnyRole(Set<String> roles) {
        return this.roles.stream().anyMatch(roles::contains);
    }
}
