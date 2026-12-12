package com.aquatriage.module4_gamification;

import java.util.List;

/** Calculates repair turnaround for the Admin Stats screen. */
final class RepairTimeCalculator {

    private RepairTimeCalculator() {
        // Not instantiable
    }

    /** Average repair days weighted by tickets resolved. Returns 0 when no tickets are resolved. */
    static double averageRepairDays(List<DepartmentStats> departments) {
        int totalTickets = 0;
        double totalDays = 0;
        for (DepartmentStats d : departments) {
            totalTickets += d.getResolvedTickets();
            totalDays += d.getResolvedTickets() * d.getAvgRepairDays();
        }
        return totalTickets == 0 ? 0 : totalDays / totalTickets; // avoid division by zero
    }
}