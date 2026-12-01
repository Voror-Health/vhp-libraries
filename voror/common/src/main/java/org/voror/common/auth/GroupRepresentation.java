package org.voror.common.auth;

public class GroupRepresentation {
    private String id;
    private String name;
    private String description;

    public GroupRepresentation() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    private java.util.Map<String, java.util.List<String>> attributes;
    private java.util.List<String> realmRoles;

    public java.util.Map<String, java.util.List<String>> getAttributes() { return attributes; }
    public void setAttributes(java.util.Map<String, java.util.List<String>> v) { this.attributes = v; }
    public java.util.List<String> getRealmRoles() { return realmRoles; }
    public void setRealmRoles(java.util.List<String> v) { this.realmRoles = v; }
}
