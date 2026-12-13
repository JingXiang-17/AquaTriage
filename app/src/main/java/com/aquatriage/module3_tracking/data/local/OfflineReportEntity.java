package com.aquatriage.module3_tracking.data.local;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.aquatriage.module3_tracking.model.DefectReport;
import com.aquatriage.module3_tracking.model.TicketStatus;

import java.util.Collections;
import java.util.UUID;

/**
 * Room entity persisting unsent defect reports and local media file paths
 * across app crashes, force-closes, and network outages (FR-9, NFR-4).
 */
@Entity(tableName = "offline_reports")
public class OfflineReportEntity {

    public static final String SYNC_STATE_QUEUED = "QUEUED";
    public static final String SYNC_STATE_SYNCING = "SYNCING";
    public static final String SYNC_STATE_FAILED = "FAILED";

    @PrimaryKey(autoGenerate = true)
    private long localId;

    @NonNull
    private String clientReportId;

    private String reporterUid;
    private String locationLabel;
    private String faculty;
    private String building;
    private String room;
    private String faultCategory;
    private String flowClass;
    private double estimatedLitresPerDay;
    private String receivingDepartment;
    private String description;
    private String doorSignLocalPath;
    private String faultVideoLocalPath;
    private double latitude;
    private double longitude;
    private long createdAt;
    private long updatedAt;
    private String syncState;
    private int retryCount;
    private String lastError;

    public OfflineReportEntity() {
        this.clientReportId = UUID.randomUUID().toString();
        long now = System.currentTimeMillis();
        this.createdAt = now;
        this.updatedAt = now;
        this.syncState = SYNC_STATE_QUEUED;
    }

    public long getLocalId() {
        return localId;
    }

    public void setLocalId(long localId) {
        this.localId = localId;
    }

    @NonNull
    public String getClientReportId() {
        return clientReportId;
    }

    public void setClientReportId(@NonNull String clientReportId) {
        this.clientReportId = clientReportId;
    }

    public String getReporterUid() {
        return reporterUid;
    }

    public void setReporterUid(String reporterUid) {
        this.reporterUid = reporterUid;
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
        return faultCategory;
    }

    public void setFaultCategory(String faultCategory) {
        this.faultCategory = faultCategory;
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

    public String getDoorSignLocalPath() {
        return doorSignLocalPath;
    }

    public void setDoorSignLocalPath(String doorSignLocalPath) {
        this.doorSignLocalPath = doorSignLocalPath;
    }

    public String getFaultVideoLocalPath() {
        return faultVideoLocalPath;
    }

    public void setFaultVideoLocalPath(String faultVideoLocalPath) {
        this.faultVideoLocalPath = faultVideoLocalPath;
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

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getSyncState() {
        return syncState;
    }

    public void setSyncState(String syncState) {
        this.syncState = syncState;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public void setRetryCount(int retryCount) {
        this.retryCount = retryCount;
    }

    public String getLastError() {
        return lastError;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
    }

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
            if (sb.length() > 0) sb.append(" â€¢ ");
            sb.append(building.trim());
        }
        if (room != null && !room.trim().isEmpty()) {
            if (sb.length() > 0) sb.append(" â€¢ ");
            sb.append(room.trim());
        }
        return sb.length() > 0 ? sb.toString() : "Queued Location";
    }

    @NonNull
    public DefectReport toDefectReport(@Nullable String doorSignPhotoUrl, @Nullable String faultVideoUrl) {
        DefectReport report = new DefectReport();
        report.setReportId(clientReportId);
        report.setReporterUid(reporterUid);
        report.setLocationLabel(locationLabel);
        report.setFaculty(faculty);
        report.setBuilding(building);
        report.setRoom(room);
        report.setFaultCategory(faultCategory);
        report.setFlowClass(flowClass);
        report.setEstimatedLitresPerDay(estimatedLitresPerDay);
        report.setReceivingDepartment(receivingDepartment);
        report.setDescription(description);
        report.setDoorSignPhotoUrl(doorSignPhotoUrl);
        report.setFaultVideoUrl(faultVideoUrl);
        report.setTicketStatus(TicketStatus.PENDING);
        report.setMeTooCount(0);
        if (reporterUid != null && !reporterUid.trim().isEmpty()) {
            report.setSubscriberUids(Collections.singletonList(reporterUid));
        }
        report.setNotFixedCount(0);
        report.setFixedConfirmed(false);
        report.setLatitude(latitude);
        report.setLongitude(longitude);
        long now = System.currentTimeMillis();
        report.setCreatedAt(createdAt > 0 ? createdAt : now);
        report.setUpdatedAt(now);
        return report;
    }
}
