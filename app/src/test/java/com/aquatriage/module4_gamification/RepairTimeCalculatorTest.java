package com.aquatriage.module4_gamification;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class RepairTimeCalculatorTest {

    private static final double DELTA = 0.0001;

    @Test
    public void averageIsWeightedByTicketsResolved() {
        List<DepartmentStats> departments = Arrays.asList(
                new DepartmentStats("A", 30, 2.0, false),
                new DepartmentStats("B", 10, 6.0, false));

        // (30 × 2.0 + 10 × 6.0) / 40 = 3.0; a plain average would wrongly give 4.0
        assertEquals(3.0, RepairTimeCalculator.averageRepairDays(departments), DELTA);
    }

    @Test
    public void singleDepartmentReturnsItsOwnAverage() {
        List<DepartmentStats> departments = Collections.singletonList(
                new DepartmentStats("A", 12, 2.5, false));

        assertEquals(2.5, RepairTimeCalculator.averageRepairDays(departments), DELTA);
    }

    @Test
    public void noResolvedTicketsGivesZeroInsteadOfDividingByZero() {
        List<DepartmentStats> none = Collections.emptyList();
        List<DepartmentStats> zeroTickets = Collections.singletonList(
                new DepartmentStats("A", 0, 5.0, false));

        assertEquals(0.0, RepairTimeCalculator.averageRepairDays(none), DELTA);
        assertEquals(0.0, RepairTimeCalculator.averageRepairDays(zeroTickets), DELTA);
    }
}