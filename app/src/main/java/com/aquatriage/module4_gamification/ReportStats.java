package com.aquatriage.module4_gamification;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;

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
                    ? unknownFaculty : report.faculty.trim().toUpperCase(Locale.ROOT);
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

    /**
     * One row per receiving department, for the Admin Stats leaderboard.
     * Known departments always appear, even with no resolved tickets yet.
     */
    static List<DepartmentStats> byDepartment(List<ReportSummary> reports, List<String> knownDepartments,
                                              String unknownDepartment) {
        Map<String, double[]> totals = new LinkedHashMap<>(); // name -> {resolved, days total, reports with days}
        for (String name : knownDepartments) {
            totals.put(name, new double[3]);
        }
        for (ReportSummary report : reports) {
            if (!report.resolved) {
                continue;
            }
            String name = matchDepartment(report.department, knownDepartments, unknownDepartment);
            double[] row = totals.get(name);
            if (row == null) {
                row = new double[3];
                totals.put(name, row);
            }
            row[0]++;
            if (report.repairDays != null) {
                row[1] += report.repairDays;
                row[2]++;
            }
        }
        List<DepartmentStats> rows = new ArrayList<>();
        for (Map.Entry<String, double[]> entry : totals.entrySet()) {
            double[] row = entry.getValue();
            double avgDays = row[2] == 0 ? 0 : row[1] / row[2];
            rows.add(new DepartmentStats(entry.getKey(), (int) row[0], avgDays, false));
        }
        return rows;
    }

    /** Matches "jpphb" to "JPPHB", etc.; anything else becomes the unknown name. */
    private static String matchDepartment(@Nullable String department, List<String> knownDepartments,
                                          String unknownDepartment) {
        if (department == null || department.trim().isEmpty()) {
            return unknownDepartment;
        }
        for (String known : knownDepartments) {
            if (known.equalsIgnoreCase(department.trim())) {
                return known;
            }
        }
        return unknownDepartment;
    }

    /** Map pins for unresolved reports that have a location. */
    static List<MapDefect> activePins(List<ReportSummary> reports) {
        List<MapDefect> pins = new ArrayList<>();
        for (ReportSummary report : reports) {
            if (!report.resolved && report.latitude != null && report.longitude != null) {
                pins.add(new MapDefect(report.place, report.latitude, report.longitude,
                        report.litresPerDay, report.reportId));
            }
        }
        return pins;
    }
}