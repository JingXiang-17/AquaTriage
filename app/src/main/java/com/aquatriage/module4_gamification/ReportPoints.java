package com.aquatriage.module4_gamification;

import androidx.annotation.Nullable;

/** Turns a report's status into AquaPoints. Plain Java so it can be unit tested. */
final class ReportPoints {

    static final int POINTS_PER_REPORT = 20;
    static final int WELCOME_BONUS = 100;

    private ReportPoints() {
    }

    /** Credited once an admin has verified the report; pending before that. */
    static PointsTransaction.Status statusFor(@Nullable String reportStatus) {
        if (reportStatus == null) {
            return PointsTransaction.Status.PENDING;
        }
        String normalized = reportStatus.trim().toUpperCase().replace(' ', '_').replace('-', '_');
        switch (normalized) {
            case "VERIFIED":
            case "IN_PROGRESS":
            case "RESOLVED":
            case "REOPENED":
                return PointsTransaction.Status.CREDITED;
            case "REJECTED":
                return PointsTransaction.Status.REJECTED;
            default:
                return PointsTransaction.Status.PENDING;
        }
    }
}