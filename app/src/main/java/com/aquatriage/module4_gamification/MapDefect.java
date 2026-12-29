package com.aquatriage.module4_gamification;

/** An active defect shown as a pin on the campus map. */
public final class MapDefect {

    private final String label;
    private final double latitude;
    private final double longitude;
    private final int litresPerDay;
    @androidx.annotation.Nullable
    private final String reportId;

    public MapDefect(String label, double latitude, double longitude, int litresPerDay) {
        this(label, latitude, longitude, litresPerDay, null);
    }

    public MapDefect(String label, double latitude, double longitude, int litresPerDay,
                     @androidx.annotation.Nullable String reportId) {
        this.label = label;
        this.latitude = latitude;
        this.longitude = longitude;
        this.litresPerDay = litresPerDay;
        this.reportId = reportId;
    }

    @androidx.annotation.Nullable
    public String getReportId() {
        return reportId;
    }

    public String getLabel() {
        return label;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public int getLitresPerDay() {
        return litresPerDay;
    }
}
