package com.aquatriage.module4_gamification;

import java.util.List;

/** Campus-wide numbers for the dashboard. Later these come from Firestore. */
public final class CampusStats {

    private final int litresLostPerDay;
    private final int litresSaved;
    private final int activeDefects;

    public CampusStats(int litresLostPerDay, int litresSaved, int activeDefects) {
        this.litresLostPerDay = litresLostPerDay;
        this.litresSaved = litresSaved;
        this.activeDefects = activeDefects;
    }

    /** Adds up the faculty rows so the KPI cards always match the breakdown. */
    public static CampusStats fromBreakdown(List<FacultyBreakdown> breakdown, int litresSaved) {
        int totalLost = 0;
        int totalActive = 0;
        for (FacultyBreakdown row : breakdown) {
            totalLost += row.getLitresLostPerDay();
            totalActive += row.getActiveDefects();
        }
        return new CampusStats(totalLost, litresSaved, totalActive);
    }

    public int getLitresLostPerDay() {
        return litresLostPerDay;
    }

    public int getLitresSaved() {
        return litresSaved;
    }

    public int getActiveDefects() {
        return activeDefects;
    }
}