package ma.tawkit.model;

import java.time.LocalDate;

public class Announcement {

    private int id;
    private Integer cityId;
    private String titleFr;
    private String titleAr;
    private String titleEn;
    private String bodyFr;
    private String bodyAr;
    private String bodyEn;
    private LocalDate startDate;
    private LocalDate endDate;
    private Integer createdBy;

    public Announcement() {
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public Integer getCityId() {
        return cityId;
    }

    public void setCityId(Integer cityId) {
        this.cityId = cityId;
    }

    public String getTitleFr() {
        return titleFr;
    }

    public void setTitleFr(String titleFr) {
        this.titleFr = titleFr;
    }

    public String getTitleAr() {
        return titleAr;
    }

    public void setTitleAr(String titleAr) {
        this.titleAr = titleAr;
    }

    public String getTitleEn() {
        return titleEn;
    }

    public void setTitleEn(String titleEn) {
        this.titleEn = titleEn;
    }

    public String getBodyFr() {
        return bodyFr;
    }

    public void setBodyFr(String bodyFr) {
        this.bodyFr = bodyFr;
    }

    public String getBodyAr() {
        return bodyAr;
    }

    public void setBodyAr(String bodyAr) {
        this.bodyAr = bodyAr;
    }

    public String getBodyEn() {
        return bodyEn;
    }

    public void setBodyEn(String bodyEn) {
        this.bodyEn = bodyEn;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public Integer getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Integer createdBy) {
        this.createdBy = createdBy;
    }

    @Override
    public String toString() {
        return "Announcement{" + "id=" + id + ", cityId=" + cityId + ", titleFr='" + titleFr + "'" + ", titleAr='" + titleAr + "'" + ", titleEn='" + titleEn + "'" + ", bodyFr='" + bodyFr + "'" + ", bodyAr='" + bodyAr + "'" + ", bodyEn='" + bodyEn + "'" + ", startDate=" + startDate + ", endDate=" + endDate + ", createdBy=" + createdBy + "}";
    }
}
