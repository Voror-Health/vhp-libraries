package org.voror.common.config;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.UUID;

public class ConfigHistory {
    private UUID id;
    private String key;
    private String oldValue;
    private String newValue;
    private LocalDateTime changedAt;
    private String changedBy;

    public ConfigHistory() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getKey() { return key; }
    public void setKey(String key) { this.key = key; }
    public String getOldValue() { return oldValue; }
    public void setOldValue(String v) { this.oldValue = v; }
    public String getNewValue() { return newValue; }
    public void setNewValue(String v) { this.newValue = v; }
    public LocalDateTime getChangedAt() { return changedAt; }
    public void setChangedAt(LocalDateTime ts) { this.changedAt = ts; }
    public String getChangedBy() { return changedBy; }
    public void setChangedBy(String user) { this.changedBy = user; }
    public Date getDtChanged() { return changedAt != null ? Date.from(changedAt.atZone(java.time.ZoneId.systemDefault()).toInstant()) : null; }
    public String getChangedFrom() { return oldValue; }
    public String getChangedTo() { return newValue; }
}
