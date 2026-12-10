package ma.tawkit.model;

import java.time.LocalDateTime;

public class NotificationItem {
    private int id;
    private String title;
    private String message;
    private String category;
    private String priority;
    private String imageUrl;
    private String targetUrl;
    private String targetType;
    private Integer targetCountryId;
    private Integer targetCityId;
    private String targetLabel;
    private String status;
    private LocalDateTime scheduledAt;
    private LocalDateTime sentAt;
    private Integer createdBy;
    private LocalDateTime createdAt;
    private int recipientCount;
    private int readCount;
    private boolean readByCurrentUser;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public String getTargetUrl() { return targetUrl; }
    public void setTargetUrl(String targetUrl) { this.targetUrl = targetUrl; }

    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }

    public Integer getTargetCountryId() { return targetCountryId; }
    public void setTargetCountryId(Integer targetCountryId) { this.targetCountryId = targetCountryId; }

    public Integer getTargetCityId() { return targetCityId; }
    public void setTargetCityId(Integer targetCityId) { this.targetCityId = targetCityId; }

    public String getTargetLabel() { return targetLabel; }
    public void setTargetLabel(String targetLabel) { this.targetLabel = targetLabel; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getScheduledAt() { return scheduledAt; }
    public void setScheduledAt(LocalDateTime scheduledAt) { this.scheduledAt = scheduledAt; }

    public LocalDateTime getSentAt() { return sentAt; }
    public void setSentAt(LocalDateTime sentAt) { this.sentAt = sentAt; }

    public Integer getCreatedBy() { return createdBy; }
    public void setCreatedBy(Integer createdBy) { this.createdBy = createdBy; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public int getRecipientCount() { return recipientCount; }
    public void setRecipientCount(int recipientCount) { this.recipientCount = recipientCount; }

    public int getReadCount() { return readCount; }
    public void setReadCount(int readCount) { this.readCount = readCount; }

    public boolean isReadByCurrentUser() { return readByCurrentUser; }
    public void setReadByCurrentUser(boolean readByCurrentUser) { this.readByCurrentUser = readByCurrentUser; }
}