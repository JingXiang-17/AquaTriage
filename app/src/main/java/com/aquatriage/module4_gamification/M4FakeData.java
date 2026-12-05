package com.aquatriage.module4_gamification;

import java.util.ArrayList;
import java.util.List;

/** All Module 4 fake data in one place, shared by every screen. Delete when Firestore is connected. */
final class M4FakeData {

    static final int LITRES_SAVED = 128400;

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

    /** Deliberately unsorted. The signed-in admin belongs to JPPHB. */
    static List<DepartmentStats> createDepartments() {
        List<DepartmentStats> list = new ArrayList<>();
        list.add(new DepartmentStats("KK12 Management", 11, 3.6, false));
        list.add(new DepartmentStats("JPPHB", 34, 2.8, true));
        list.add(new DepartmentStats("Engineering Facilities", 9, 4.1, false));
        list.add(new DepartmentStats("FSKTM Facilities", 14, 1.9, false));
        list.add(new DepartmentStats("KK10 Management", 12, 2.2, false));
        return list;
    }
}