package ma.tawkit.model;

import java.time.LocalDateTime;

public class AuditLog {

    private long id;
    private Integer userId;
    private String action;
    private String entity;
    private String details;
    private LocalDateTime createdAt;

    public AuditLog() {
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getEntity() {
        return entity;
    }

    public void setEntity(String entity) {
        this.entity = entity;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return "AuditLog{" + "id=" + id + ", userId=" + userId + ", action='" + action + "'" + ", entity='" + entity + "'" + ", details='" + details + "'" + ", createdAt=" + createdAt + "}";
    }
}
