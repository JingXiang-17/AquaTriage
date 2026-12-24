package com.aquatriage.module4_gamification;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ReportStatsTest {

    private static ReportSummary active(String faculty, int litres) {
        return new ReportSummary(faculty, "Room", litres, false, 3.12, 101.65);
    }

    private static ReportSummary resolved(String faculty, int litres) {
        return new ReportSummary(faculty, "Room", litres, true, 3.12, 101.65);
    }

    @Test
    public void onlyUnresolvedReportsCountAsWaterLost() {
        List<ReportSummary> reports = Arrays.asList(
                active("FSKTM", 600), active("FSKTM", 400), resolved("FSKTM", 300));

        FacultyBreakdown row = ReportStats.byFaculty(reports, "Other").get(0);

        assertEquals(1000, row.getLitresLostPerDay());
        assertEquals(2, row.getActiveDefects());
        assertEquals(1, row.getResolvedDefects());
        assertEquals(300, ReportStats.litresSavedPerDay(reports));
    }

    @Test
    public void blankFacultyIsGroupedAsUnknown() {
        List<ReportSummary> reports = Arrays.asList(active("", 100), active(null, 50));

        List<FacultyBreakdown> rows = ReportStats.byFaculty(reports, "Other");

        assertEquals(1, rows.size());
        assertEquals("Other", rows.get(0).getName());
        assertEquals(150, rows.get(0).getLitresLostPerDay());
    }

    @Test
    public void resolvedStatusIsCaseInsensitive() {
        assertTrue(ReportStats.isResolved("Resolved"));
        assertTrue(ReportStats.isResolved("RESOLVED"));
        assertEquals(false, ReportStats.isResolved("In Progress"));
    }
}