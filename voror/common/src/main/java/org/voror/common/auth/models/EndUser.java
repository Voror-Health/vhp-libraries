package org.voror.common.auth.models;

import java.util.UUID;

public class EndUser {
    private UUID userId;
    private String firstName;
    private String lastName;
    private String email;
    private boolean enabled;

    public EndUser() {}

    public UUID getUserId() { return userId; }
    public void setUserId(UUID id) { this.userId = id; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String fn) { this.firstName = fn; }
    public String getLastName() { return lastName; }
    public void setLastName(String ln) { this.lastName = ln; }
    public String getEmail() { return email; }
    public void setEmail(String e) { this.email = e; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean en) { this.enabled = en; }
}
