package com.aquatriage.module4_gamification;

import androidx.annotation.Nullable;

/** The fields Module 4 needs from one Module 1 report. Plain Java so it can be unit tested. */
final class ReportSummary {

    final String faculty;
    final String place;
    final String department;
    final int litresPerDay;
    final boolean resolved;
    @Nullable
    final Double repairDays; // days from report to resolution; null if not resolved or unknown
    @Nullable
    final Double latitude;
    @Nullable
    final Double longitude;
    @Nullable
    final String reportId;

    ReportSummary(String faculty, String place, String department, int litresPerDay, boolean resolved,
                  @Nullable Double repairDays, @Nullable Double latitude, @Nullable Double longitude) {
        this(faculty, place, department, litresPerDay, resolved, repairDays, latitude, longitude, null);
    }

    ReportSummary(String faculty, String place, String department, int litresPerDay, boolean resolved,
                  @Nullable Double repairDays, @Nullable Double latitude, @Nullable Double longitude,
                  @Nullable String reportId) {
        this.faculty = faculty;
        this.place = place;
        this.department = department;
        this.litresPerDay = litresPerDay;
        this.resolved = resolved;
        this.repairDays = repairDays;
        this.latitude = latitude;
        this.longitude = longitude;
        this.reportId = reportId;
    }
}