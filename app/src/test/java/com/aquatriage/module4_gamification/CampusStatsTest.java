package com.aquatriage.module4_gamification;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class CampusStatsTest {

    @Test
    public void totalsAddUpTheBreakdownRows() {
        List<FacultyBreakdown> rows = Arrays.asList(
                new FacultyBreakdown("A", 1000, 3, 5),
                new FacultyBreakdown("B", 500, 2, 1));

        CampusStats stats = CampusStats.fromBreakdown(rows, 128400);

        assertEquals(1500, stats.getLitresLostPerDay());
        assertEquals(5, stats.getActiveDefects());
        assertEquals(128400, stats.getLitresSaved());
    }

    @Test
    public void emptyBreakdownGivesZeroTotals() {
        List<FacultyBreakdown> rows = Collections.emptyList();

        CampusStats stats = CampusStats.fromBreakdown(rows, 0);

        assertEquals(0, stats.getLitresLostPerDay());
        assertEquals(0, stats.getActiveDefects());
    }
}