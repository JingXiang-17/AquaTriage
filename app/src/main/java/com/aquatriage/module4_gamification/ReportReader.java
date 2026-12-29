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
                report.getDouble("longitude"),
                report.getId());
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

    /** Days from report to repair: Module 3 writes "resolvedAt" (older reports only have "updatedAt"). */
    private static Double repairDays(DocumentSnapshot report) {
        Long created = millis(report, "createdAt");
        Long resolved = millis(report, "resolvedAt");
        if (resolved == null) {
            resolved = millis(report, "updatedAt");
        }
        if (created == null || resolved == null) {
            return null;
        }
        long elapsed = resolved - created;
        return elapsed < 0 ? null : elapsed / DAY_MILLIS;
    }

    /** Reads a time field saved either as a Firestore Timestamp (Module 1) or as epoch millis (Module 3). */
    static Long millis(DocumentSnapshot report, String field) {
        Object value = report.get(field);
        if (value instanceof Timestamp) {
            return ((Timestamp) value).toDate().getTime();
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return null;
    }
}