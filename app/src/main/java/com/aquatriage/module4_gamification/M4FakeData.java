package com.aquatriage.module4_gamification;

import java.util.ArrayList;
import java.util.List;

/** All Module 4 fake data in one place, shared by every screen. Delete when Firestore is connected. */
final class M4FakeData {

    static final int LITRES_SAVED = 128400;
    /** Prototype target only; the real target is a group/admin decision. */
    static final int LOSS_TARGET_PER_DAY = 3000;

    /** Rough map centre near UM. PLACEHOLDER: replace with verified coordinates (DESIGN.md §17). */
    static final double CAMPUS_LAT = 3.1220;
    static final double CAMPUS_LNG = 101.6560;

    private M4FakeData() {
        // Utility class: no objects needed
    }

    /** Deliberately unsorted. Losses add up to 4,860 L/day; active defects to 23. */
    static List<FacultyBreakdown> createBreakdown() {
        List<FacultyBreakdown> list = new ArrayList<>();
        list.add(new FacultyBreakdown("KK10", 640, 4, 12));
        list.add(new FacultyBreakdown("FSKTM", 1620, 6, 14));
        list.add(new FacultyBreakdown("Faculty of Science", 260, 3, 6));
        list.add(new FacultyBreakdown("KK12", 1380, 5, 11));
        list.add(new FacultyBreakdown("Faculty of Engineering", 960, 5, 9));
        return list;
    }

    /**
     * Deliberately unsorted. Uses the same 3 receiving departments as Module 2's
     * Department enum (JPPHB, Faculty Facilities, Kolej Kediaman). The signed-in admin belongs to JPPHB.
     */
    static List<DepartmentStats> createDepartments() {
        List<DepartmentStats> list = new ArrayList<>();
        list.add(new DepartmentStats("Kolej Kediaman", 23, 2.9, false));
        list.add(new DepartmentStats("JPPHB", 34, 2.8, true));
        list.add(new DepartmentStats("Faculty Facilities", 23, 2.8, false));
        return list;
    }

    /** Average L/day for each of the last 8 weeks, oldest first. The last value is replaced by the live total. */
    static int[] createWeeklyLossTrend() {
        return new int[] {6200, 5900, 6400, 5600, 5300, 5050, 5200, 4860};
    }
    /** PLACEHOLDER positions near UM, not verified. Replace with the real location registry. */
    static List<MapDefect> createMapDefects() {
        List<MapDefect> list = new ArrayList<>();
        list.add(new MapDefect("FSKTM · Bilik Kuliah 2", 3.1275, 101.6510, 620));
        list.add(new MapDefect("KK12 · washroom", 3.1185, 101.6610, 450));
        list.add(new MapDefect("Engineering · pantry", 3.1180, 101.6535, 380));
        list.add(new MapDefect("Science · lab sink", 3.1228, 101.6490, 260));
        list.add(new MapDefect("KK10 · water dispenser", 3.1250, 101.6600, 0)); // non-leak fault = 0 L/day
        return list;
    }

    /** PLACEHOLDER zones. Real low-lying spots still need collecting (DESIGN.md §17.2). */
    static List<FloodZoneCircle> createFloodZones() {
        List<FloodZoneCircle> list = new ArrayList<>();
        list.add(new FloodZoneCircle("Jalan Lingkungan Budi stretch", 3.1200, 101.6575, 300,
                FloodZoneCircle.Risk.ELEVATED));
        list.add(new FloodZoneCircle("Lakeside path", 3.1240, 101.6545, 300,
                FloodZoneCircle.Risk.LOW));
        return list;
    }
}