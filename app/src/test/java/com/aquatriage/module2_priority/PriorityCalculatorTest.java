package com.aquatriage.module2_priority;

import org.junit.Test;

import static com.aquatriage.module2_priority.TestTickets.pending;
import static com.aquatriage.module2_priority.TestTickets.ticket;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class PriorityCalculatorTest {
    @Test
    public void scoreFollowsPrdFormula() {
        assertEquals(1203.0, PriorityCalculator.calculateScore(1200, 3, 1.0), 0.0001);
        assertEquals(1203.0, PriorityCalculator.calculateScore(pending("a", 1200, 3, 0L)), 0.0001);
    }

    @Test
    public void operationalFaultScoresOnlyItsMeToos() {
        assertEquals(4.0, PriorityCalculator.calculateScore(pending("a", 0, 4, 0L)), 0.0001);
    }

    @Test
    public void meTooWeightScalesTheVoteCount() {
        assertEquals(150.0, PriorityCalculator.calculateScore(0, 3, 50.0), 0.0001);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNegativeInputs() {
        PriorityCalculator.calculateScore(-1, 0, 1.0);
    }

    @Test
    public void levelsUseThresholds() {
        assertEquals(PriorityLevel.HIGH,
                PriorityCalculator.levelFor(PriorityCalculator.HIGH_THRESHOLD));
        assertEquals(PriorityLevel.MEDIUM,
                PriorityCalculator.levelFor(PriorityCalculator.MEDIUM_THRESHOLD));
        assertEquals(PriorityLevel.LOW,
                PriorityCalculator.levelFor(PriorityCalculator.MEDIUM_THRESHOLD - 0.1));
    }

    @Test
    public void reopenedTicketsComeFirstEvenWithLowerScore() {
        Ticket bigLeak = pending("big", 1200, 0, 0L);
        Ticket reopened = ticket("re", "LOC-re", 10, 0, TicketStatus.REOPENED, 0L);
        assertTrue(PriorityCalculator.QUEUE_ORDER.compare(reopened, bigLeak) < 0);
    }

    @Test
    public void olderTicketWinsATie() {
        Ticket older = pending("old", 100, 0, 1_000L);
        Ticket newer = pending("new", 100, 0, 2_000L);
        assertTrue(PriorityCalculator.QUEUE_ORDER.compare(older, newer) < 0);
    }
}
