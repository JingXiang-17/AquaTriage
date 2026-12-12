package com.aquatriage.module4_gamification;

/** Repair performance for one receiving department. */
public final class DepartmentStats {

    private final String name;
    private final int resolvedTickets;
    private final double avgRepairDays; // average days from report to resolution
    private final boolean isMine;       // the signed-in admin's department

    public DepartmentStats(String name, int resolvedTickets, double avgRepairDays, boolean isMine) {
        this.name = name;
        this.resolvedTickets = resolvedTickets;
        this.avgRepairDays = avgRepairDays;
        this.isMine = isMine;
    }

    public String getName() {
        return name;
    }

    public int getResolvedTickets() {
        return resolvedTickets;
    }

    public double getAvgRepairDays() {
        return avgRepairDays;
    }

    public boolean isMine() {
        return isMine;
    }
}