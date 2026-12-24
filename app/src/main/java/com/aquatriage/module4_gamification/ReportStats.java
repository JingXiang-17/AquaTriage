package com.aquatriage.module4_gamification;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Turns real reports into Dashboard numbers. Plain Java so it can be unit tested. */
final class ReportStats {

    private ReportStats() {
    }

    /** True once Module 3 has marked the report as fixed. */
    static boolean isResolved(@Nullable String status) {
        return status != null && "RESOLVED".equals(status.trim().toUpperCase());
    }

    /** One row per faculty or college. Only unresolved reports count as water lost. */
    static List<FacultyBreakdown> byFaculty(List<ReportSummary> reports, String unknownFaculty) {
        Map<String, int[]> totals = new LinkedHashMap<>(); // name -> {litres lost, active, resolved}
        for (ReportSummary report : reports) {
            String name = report.faculty == null || report.faculty.trim().isEmpty()
                    ? unknownFaculty : report.faculty.trim();
            int[] row = totals.get(name);
            if (row == null) {
                row = new int[3];
                totals.put(name, row);
            }
            if (report.resolved) {
                row[2]++;
            } else {
                row[0] += report.litresPerDay;
                row[1]++;
            }
        }
        List<FacultyBreakdown> rows = new ArrayList<>();
        for (Map.Entry<String, int[]> entry : totals.entrySet()) {
            int[] row = entry.getValue();
            rows.add(new FacultyBreakdown(entry.getKey(), row[0], row[1], row[2]));
        }
        return rows;
    }

    /** Daily water no longer lost thanks to fixed leaks. */
    static int litresSavedPerDay(List<ReportSummary> reports) {
        int total = 0;
        for (ReportSummary report : reports) {
            if (report.resolved) {
                total += report.litresPerDay;
            }
        }
        return total;
    }

    /** Map pins for unresolved reports that have a location. */
    static List<MapDefect> activePins(List<ReportSummary> reports) {
        List<MapDefect> pins = new ArrayList<>();
        for (ReportSummary report : reports) {
            if (!report.resolved && report.latitude != null && report.longitude != null) {
                pins.add(new MapDefect(report.place, report.latitude, report.longitude, report.litresPerDay));
            }
        }
        return pins;
    }
}