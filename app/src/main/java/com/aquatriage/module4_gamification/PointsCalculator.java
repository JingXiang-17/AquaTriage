package com.aquatriage.module4_gamification;

import java.util.List;

/** Calculates AquaPoints totals from the points log. */
final class PointsCalculator {

    private PointsCalculator() {
        // Not instantiable
    }

    /** Sum of credited amounts. Redemptions are negative, so they reduce the balance. */
    static int creditedBalance(List<PointsTransaction> transactions) {
        return sumByStatus(transactions, PointsTransaction.Status.CREDITED);
    }

    /** Sum of amounts still awaiting validation. */
    static int pendingTotal(List<PointsTransaction> transactions) {
        return sumByStatus(transactions, PointsTransaction.Status.PENDING);
    }

    /** Points earned so far (credited, ignoring what was spent). Used for leaderboard ranking. */
    static int earnedTotal(List<PointsTransaction> transactions) {
        int total = 0;
        for (PointsTransaction t : transactions) {
            if (t.getStatus() == PointsTransaction.Status.CREDITED && t.getAmount() > 0) {
                total += t.getAmount();
            }
        }
        return total;
    }
    private static int sumByStatus(List<PointsTransaction> transactions, PointsTransaction.Status status) {
        int total = 0;
        for (PointsTransaction t : transactions) {
            if (t.getStatus() == status) {
                total += t.getAmount();
            }
        }
        return total;
    }
}