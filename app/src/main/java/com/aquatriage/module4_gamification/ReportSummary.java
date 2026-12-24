package com.aquatriage.module4_gamification;

import androidx.annotation.Nullable;

/** The fields Module 4 needs from one Module 1 report. Plain Java so it can be unit tested. */
final class ReportSummary {

    final String faculty;
    final String place;
    final int litresPerDay;
    final boolean resolved;
    @Nullable
    final Double latitude;
    @Nullable
    final Double longitude;

    ReportSummary(String faculty, String place, int litresPerDay, boolean resolved,
                  @Nullable Double latitude, @Nullable Double longitude) {
        this.faculty = faculty;
        this.place = place;
        this.litresPerDay = litresPerDay;
        this.resolved = resolved;
        this.latitude = latitude;
        this.longitude = longitude;
    }
}