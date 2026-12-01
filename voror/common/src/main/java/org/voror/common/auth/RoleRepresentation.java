package org.voror.common.auth;

public class RoleRepresentation {
    private String id;
    private String name;
    private String description;

    public RoleRepresentation() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    private boolean composite;
    public boolean isComposite() { return composite; }
    public void setComposite(boolean v) { this.composite = v; }
}
