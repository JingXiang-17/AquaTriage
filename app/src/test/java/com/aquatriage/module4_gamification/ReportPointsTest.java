package com.aquatriage.module4_gamification;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ReportPointsTest {

    @Test
    public void newReportsArePending() {
        assertEquals(PointsTransaction.Status.PENDING, ReportPoints.statusFor("Pending"));
        assertEquals(PointsTransaction.Status.PENDING, ReportPoints.statusFor(null));
    }

    @Test
    public void verifiedOrLaterReportsAreCredited() {
        assertEquals(PointsTransaction.Status.CREDITED, ReportPoints.statusFor("VERIFIED"));
        assertEquals(PointsTransaction.Status.CREDITED, ReportPoints.statusFor("In Progress"));
        assertEquals(PointsTransaction.Status.CREDITED, ReportPoints.statusFor("RESOLVED"));
    }

    @Test
    public void rejectedReportIsNotPendingOrCredited() {
        assertEquals(PointsTransaction.Status.REJECTED,
                ReportPoints.statusFor("REJECTED"));
    }
}