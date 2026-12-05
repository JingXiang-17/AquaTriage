package com.aquatriage.module4_gamification;

/** Water impact for one faculty or residential college. */
public final class FacultyBreakdown {

    private final String name;
    private final int litresLostPerDay;
    private final int activeDefects;
    private final int resolvedDefects;

    public FacultyBreakdown(String name, int litresLostPerDay, int activeDefects, int resolvedDefects) {
        this.name = name;
        this.litresLostPerDay = litresLostPerDay;
        this.activeDefects = activeDefects;
        this.resolvedDefects = resolvedDefects;
    }

    public String getName() {
        return name;
    }

    public int getLitresLostPerDay() {
        return litresLostPerDay;
    }

    public int getActiveDefects() {
        return activeDefects;
    }

    public int getResolvedDefects() {
        return resolvedDefects;
    }
}