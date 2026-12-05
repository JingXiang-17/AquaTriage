package com.aquatriage.module4_gamification;

/** Campus-wide numbers for the dashboard. Later these come from Firestore. */
public final class CampusStats {

    private final int litresLostPerDay; // sum of estimated loss on all active tickets
    private final int litresSaved;      // cumulative, from resolved tickets
    private final int activeDefects;    // tickets not yet resolved

    public CampusStats(int litresLostPerDay, int litresSaved, int activeDefects) {
        this.litresLostPerDay = litresLostPerDay;
        this.litresSaved = litresSaved;
        this.activeDefects = activeDefects;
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