package com.aquatriage.module4_gamification;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;

/** Reads one Firestore report (Module 1's "reports" collection) into a ReportSummary. */
final class ReportReader {

    private static final double DAY_MILLIS = 24.0 * 60 * 60 * 1000;

    private ReportReader() {
    }

    static ReportSummary toSummary(DocumentSnapshot report, String fallbackPlace) {
        Double litres = report.getDouble("estimatedLitresPerDay");
        boolean resolved = ReportStats.isResolved(report.getString("status"));
        return new ReportSummary(
                report.getString("faculty"),
                placeOf(report, fallbackPlace),
                report.getString("receivingDepartment"),
                litres == null ? 0 : (int) Math.round(litres),
                resolved,
                resolved ? repairDays(report) : null,
                report.getDouble("latitude"),
                report.getDouble("longitude"));
    }

    /** "Building · Room", or the fallback when both are blank. */
    private static String placeOf(DocumentSnapshot report, String fallbackPlace) {
        String building = report.getString("building");
        String room = report.getString("room");
        String place = building == null ? "" : building.trim();
        if (room != null && !room.trim().isEmpty()) {
            place = place.isEmpty() ? room.trim() : place + " · " + room.trim();
        }
        return place.isEmpty() ? fallbackPlace : place;
    }

    /** Module 3 saves "updatedAt" (millis) when it marks a report resolved. */
    private static Double repairDays(DocumentSnapshot report) {
        Timestamp createdAt = report.getTimestamp("createdAt");
        Long updatedAt = report.getLong("updatedAt");
        if (createdAt == null || updatedAt == null) {
            return null;
        }
        long millis = updatedAt - createdAt.toDate().getTime();
        return millis < 0 ? null : millis / DAY_MILLIS;
    }
}