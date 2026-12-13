package com.aquatriage.module2_priority;

import java.util.Comparator;

/**
 * Priority score and queue ordering for the admin queue.
 *
 * <p>PRD formula: {@code PriorityScore = Estimated Litres/Day + Me-Too Count}.
 * {@link #ME_TOO_WEIGHT} is 1 to match the PRD exactly. DESIGN.md §16 flags that this adds
 * two different units (a 1,200 L/day leak outweighs any realistic number of Me Toos, and a
 * 0 L/day operational fault always ranks low). Change the weight here once the team decides.</p>
 *
 * <p>The High / Medium / Low thresholds are PLACEHOLDERS: the PRD does not define them.</p>
 */
public final class PriorityCalculator {
    /** Multiplier applied to the Me-Too count. 1.0 = PRD formula as written. */
    public static final double ME_TOO_WEIGHT = 1.0;

    /** Placeholder: score at or above this is High. Not from the PRD. */
    public static final double HIGH_THRESHOLD = 500.0;

    /** Placeholder: score at or above this (and below High) is Medium. Not from the PRD. */
    public static final double MEDIUM_THRESHOLD = 50.0;

    /**
     * Admin queue order, first = most urgent:
     * <ol>
     *     <li>Reopened tickets first (FR-6: a reopened ticket "returns to the top of the admin
     *     queue").</li>
     *     <li>Higher priority score.</li>
     *     <li>Older ticket first when scores tie, so nothing waits forever.</li>
     *     <li>Ticket ID, so the order is always stable.</li>
     * </ol>
     */
    public static final Comparator<Ticket> QUEUE_ORDER = new Comparator<Ticket>() {
        @Override
        public int compare(Ticket first, Ticket second) {
            boolean firstReopened = first.getStatus() == TicketStatus.REOPENED;
            boolean secondReopened = second.getStatus() == TicketStatus.REOPENED;
            if (firstReopened != secondReopened) {
                return firstReopened ? -1 : 1;
            }
            int byScore = Double.compare(calculateScore(second), calculateScore(first));
            if (byScore != 0) {
                return byScore;
            }
            int byAge = Long.compare(first.getCreatedAtMillis(), second.getCreatedAtMillis());
            if (byAge != 0) {
                return byAge;
            }
            return first.getId().compareTo(second.getId());
        }
    };

    private PriorityCalculator() {
    }

    public static double calculateScore(int litresPerDay, int meTooCount, double meTooWeight) {
        if (litresPerDay < 0 || meTooCount < 0 || meTooWeight < 0) {
            throw new IllegalArgumentException("Score inputs must be 0 or more.");
        }
        return litresPerDay + meTooWeight * meTooCount;
    }

    public static double calculateScore(Ticket ticket) {
        return calculateScore(ticket.getLitresPerDay(), ticket.getMeTooCount(), ME_TOO_WEIGHT);
    }

    public static PriorityLevel levelFor(double score) {
        if (score >= HIGH_THRESHOLD) {
            return PriorityLevel.HIGH;
        }
        if (score >= MEDIUM_THRESHOLD) {
            return PriorityLevel.MEDIUM;
        }
        return PriorityLevel.LOW;
    }

    public static PriorityLevel levelFor(Ticket ticket) {
        return levelFor(calculateScore(ticket));
    }
}
