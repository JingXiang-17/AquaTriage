package com.aquatriage.module3_tracking.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.IgnoreExtraProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Firestore domain model for a campus infrastructure defect report.
 */
@IgnoreExtraProperties
public class DefectReport {

    private String reportId;
    private String reporterUid;
    /** Display name captured at submit time, shown on the Case Tracking screen. */
    private String reporterName;
    private String locationLabel;
    private String faculty;
    private String building;
    private String room;
    private String faultCategory;
    // Module 1 currently persists this legacy field name.
    private String category;
    private String flowClass;
    private double estimatedLitresPerDay;
    private String receivingDepartment;
    private String description;
    private String doorSignPhotoUrl;
    private String faultVideoUrl;
    // Module 1 uploads these Storage paths before the report document is written;
    // URLs are resolved on read.
    private String photoStoragePath;
    private String videoStoragePath;
    private String afterRepairPhotoUrl;
    private String afterRepairPhotoStoragePath;
    private String status;
    /** Admin's explanation, present when status is REJECTED. */
    private String rejectionReason;
    /** Per-side "clear rejected ticket" flags: clearing hides it only for that side. */
    private boolean rejectedClearedByStudent;
    private boolean rejectedClearedByAdmin;
    private int meTooCount;
    private List<String> meTooVoterUids;
    private List<String> subscriberUids;
    private List<String> notFixedVoterIds;
    private int notFixedCount;
    private boolean fixedConfirmed;
    private double latitude;
    private double longitude;
    private long createdAt;
    private long updatedAt;
    private long resolvedAt;
    private boolean demo;

    @Exclude
    public boolean isDemo() { return demo; }

    public void setDemo(boolean demo) { this.demo = demo; }

    public DefectReport() {
        this.status = TicketStatus.PENDING.getValue();
        this.subscriberUids = new ArrayList<>();
        this.notFixedVoterIds = new ArrayList<>();
        this.meTooVoterUids = new ArrayList<>();
    }

    public String getReportId() {
        return reportId;
    }

    public void setReportId(String reportId) {
        this.reportId = reportId;
    }

    public String getReporterUid() {
        return reporterUid;
    }

    public void setReporterUid(String reporterUid) {
        this.reporterUid = reporterUid;
    }

    public String getReporterName() {
        return reporterName;
    }

    public void setReporterName(String reporterName) {
        this.reporterName = reporterName;
    }

    public String getLocationLabel() {
        return locationLabel;
    }

    public void setLocationLabel(String locationLabel) {
        this.locationLabel = locationLabel;
    }

    public String getFaculty() {
        return faculty;
    }

    public void setFaculty(String faculty) {
        this.faculty = faculty;
    }

    public String getBuilding() {
        return building;
    }

    public void setBuilding(String building) {
        this.building = building;
    }

    public String getRoom() {
        return room;
    }

    public void setRoom(String room) {
        this.room = room;
    }

    public String getFaultCategory() {
        return faultCategory != null && !faultCategory.trim().isEmpty() ? faultCategory : category;
    }

    public void setFaultCategory(String faultCategory) {
        this.faultCategory = faultCategory;
    }

    @Exclude
    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getFlowClass() {
        return flowClass;
    }

    public void setFlowClass(String flowClass) {
        this.flowClass = flowClass;
    }

    public double getEstimatedLitresPerDay() {
        return estimatedLitresPerDay;
    }

    public void setEstimatedLitresPerDay(double estimatedLitresPerDay) {
        this.estimatedLitresPerDay = estimatedLitresPerDay;
    }

    public String getReceivingDepartment() {
        return receivingDepartment;
    }

    public void setReceivingDepartment(String receivingDepartment) {
        this.receivingDepartment = receivingDepartment;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getDoorSignPhotoUrl() {
        return doorSignPhotoUrl;
    }

    public void setDoorSignPhotoUrl(String doorSignPhotoUrl) {
        this.doorSignPhotoUrl = doorSignPhotoUrl;
    }

    public String getFaultVideoUrl() {
        return faultVideoUrl;
    }

    public void setFaultVideoUrl(String faultVideoUrl) {
        this.faultVideoUrl = faultVideoUrl;
    }

    public String getDoorSignPhotoPath() {
        return photoStoragePath;
    }

    public void setPhotoStoragePath(String photoStoragePath) {
        this.photoStoragePath = photoStoragePath;
    }

    public String getFaultVideoStoragePath() {
        return videoStoragePath;
    }

    public void setVideoStoragePath(String videoStoragePath) {
        this.videoStoragePath = videoStoragePath;
    }

    public String getPhotoStoragePath() {
        return photoStoragePath;
    }

    public String getVideoStoragePath() {
        return videoStoragePath;
    }

    public String getAfterRepairPhotoUrl() {
        return afterRepairPhotoUrl;
    }

    public void setAfterRepairPhotoUrl(String afterRepairPhotoUrl) {
        this.afterRepairPhotoUrl = afterRepairPhotoUrl;
    }

    public String getAfterRepairPhotoStoragePath() {
        return afterRepairPhotoStoragePath;
    }

    public void setAfterRepairPhotoStoragePath(String afterRepairPhotoStoragePath) {
        this.afterRepairPhotoStoragePath = afterRepairPhotoStoragePath;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getMeTooCount() {
        return meTooCount;
    }

    public void setMeTooCount(int meTooCount) {
        this.meTooCount = meTooCount;
    }

    public List<String> getMeTooVoterUids() {
        return meTooVoterUids;
    }

    public void setMeTooVoterUids(List<String> meTooVoterUids) {
        this.meTooVoterUids = meTooVoterUids == null
                ? new ArrayList<>() : new ArrayList<>(meTooVoterUids);
    }

    @NonNull
    public List<String> getSubscriberUids() {
        if (subscriberUids == null) {
            subscriberUids = new ArrayList<>();
        }
        return subscriberUids;
    }

    public void setSubscriberUids(@Nullable List<String> subscriberUids) {
        this.subscriberUids = subscriberUids != null ? subscriberUids : new ArrayList<>();
    }

    @NonNull
    public List<String> getNotFixedVoterIds() {
        if (notFixedVoterIds == null) {
            notFixedVoterIds = new ArrayList<>();
        }
        return notFixedVoterIds;
    }

    public void setNotFixedVoterIds(@Nullable List<String> notFixedVoterIds) {
        this.notFixedVoterIds = notFixedVoterIds != null ? notFixedVoterIds : new ArrayList<>();
    }

    public int getNotFixedCount() {
        return notFixedCount;
    }

    public void setNotFixedCount(int notFixedCount) {
        this.notFixedCount = notFixedCount;
    }

    public boolean isFixedConfirmed() {
        return fixedConfirmed;
    }

    public void setFixedConfirmed(boolean fixedConfirmed) {
        this.fixedConfirmed = fixedConfirmed;
    }

    public double getLatitude() {
        return latitude;
    }

    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * Firestore writes createdAt as a server timestamp; accept both the
     * Timestamp object and a raw long so deserialization never crashes.
     */
    public void setCreatedAt(Object createdAt) {
        this.createdAt = toEpochMillis(createdAt, 0L);
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Object updatedAt) {
        this.updatedAt = toEpochMillis(updatedAt, this.createdAt);
    }

    private static long toEpochMillis(@Nullable Object value, long fallback) {
        if (value instanceof Long) {
            return (Long) value;
        }
        if (value instanceof com.google.firebase.Timestamp) {
            return ((com.google.firebase.Timestamp) value).toDate().getTime();
        }
        return fallback;
    }

    public long getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(long resolvedAt) {
        this.resolvedAt = resolvedAt;
    }

    @Exclude
    @NonNull
    public TicketStatus getTicketStatus() {
        return TicketStatus.fromValue(status);
    }

    @Exclude
    public void setTicketStatus(@NonNull TicketStatus ticketStatus) {
        this.status = ticketStatus.getValue();
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public boolean isRejectedClearedByStudent() {
        return rejectedClearedByStudent;
    }

    public void setRejectedClearedByStudent(boolean cleared) {
        this.rejectedClearedByStudent = cleared;
    }

    public boolean isRejectedClearedByAdmin() {
        return rejectedClearedByAdmin;
    }

    public void setRejectedClearedByAdmin(boolean cleared) {
        this.rejectedClearedByAdmin = cleared;
    }

    @Exclude
    public double getPriorityScore() {
        return Math.max(0d, estimatedLitresPerDay) + Math.max(0, meTooCount);
    }

    @Exclude
    public boolean hasUserVotedNotFixed(@Nullable String uid) {
        return uid != null && getNotFixedVoterIds().contains(uid);
    }

    public boolean isCommunityVerifier(@Nullable String uid) {
        return uid != null
                && (uid.equals(reporterUid) || getSubscriberUids().contains(uid));
    }

    @Exclude
    @NonNull
    public String getDisplayLocation() {
        if (locationLabel != null && !locationLabel.trim().isEmpty()) {
            return locationLabel.trim();
        }
        StringBuilder sb = new StringBuilder();
        if (faculty != null && !faculty.trim().isEmpty()) {
            sb.append(faculty.trim());
        }
        if (building != null && !building.trim().isEmpty()) {
            if (sb.length() > 0) sb.append(" • ");
            sb.append(building.trim());
        }
        if (room != null && !room.trim().isEmpty()) {
            if (sb.length() > 0) sb.append(" • ");
            sb.append(room.trim());
        }
        return sb.length() > 0 ? sb.toString() : "Unknown Location";
    }

    @Exclude
    @NonNull
    public String getFormattedWaterLoss() {
        if (estimatedLitresPerDay <= 0d) {
            return "0 L/day (Operational fault, no water loss)";
        }
        return String.format(Locale.US, "≈ %,.0f L/day", estimatedLitresPerDay);
    }
}
