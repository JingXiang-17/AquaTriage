package com.aquatriage.module4_gamification;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class PointsCalculatorTest {

    private static PointsTransaction credited(int amount) {
        return new PointsTransaction("test", amount, PointsTransaction.Status.CREDITED, 0L);
    }

    private static PointsTransaction pending(int amount) {
        return new PointsTransaction("test", amount, PointsTransaction.Status.PENDING, 0L);
    }

    @Test
    public void balanceCountsOnlyCreditedEntries() {
        List<PointsTransaction> log = Arrays.asList(credited(150), credited(100), pending(20));

        assertEquals(250, PointsCalculator.creditedBalance(log));
    }

    @Test
    public void redemptionReducesBalance() {
        List<PointsTransaction> log = Arrays.asList(credited(350), credited(-200));

        assertEquals(150, PointsCalculator.creditedBalance(log));
    }

    @Test
    public void pendingCountsOnlyPendingEntries() {
        List<PointsTransaction> log = Arrays.asList(credited(150), pending(20), pending(20));

        assertEquals(40, PointsCalculator.pendingTotal(log));
    }

    @Test
    public void emptyLogGivesZeroTotals() {
        List<PointsTransaction> log = Collections.emptyList();

        assertEquals(0, PointsCalculator.creditedBalance(log));
        assertEquals(0, PointsCalculator.pendingTotal(log));
    }

    @Test
    public void earnedIgnoresSpendingAndPending() {
        List<PointsTransaction> log = Arrays.asList(credited(100), credited(20), credited(-100), pending(20));

        assertEquals(120, PointsCalculator.earnedTotal(log));
    }
}