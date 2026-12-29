package com.aquatriage.module3_tracking.model;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TicketLifecycleTest {

    @Test
    public void ticketStatus_fromValue_parsesAllStates() {
        assertEquals(TicketStatus.PENDING_SYNC, TicketStatus.fromValue("PENDING_SYNC"));
        assertEquals(TicketStatus.PENDING_SYNC, TicketStatus.fromValue("Pending Sync"));
        assertEquals(TicketStatus.PENDING, TicketStatus.fromValue("PENDING"));
        assertEquals(TicketStatus.VERIFIED, TicketStatus.fromValue("verified"));
        assertEquals(TicketStatus.IN_PROGRESS, TicketStatus.fromValue("In Progress"));
        assertEquals(TicketStatus.RESOLVED, TicketStatus.fromValue("RESOLVED"));
        assertEquals(TicketStatus.REOPENED, TicketStatus.fromValue("REOPENED"));
    }

    @Test
    public void ticketStatus_timelineStepIndices_matchLifecycle() {
        assertEquals(0, TicketStatus.PENDING_SYNC.getTimelineStepIndex());
        assertEquals(1, TicketStatus.PENDING.getTimelineStepIndex());
        assertEquals(2, TicketStatus.VERIFIED.getTimelineStepIndex());
        assertEquals(3, TicketStatus.IN_PROGRESS.getTimelineStepIndex());
        assertEquals(4, TicketStatus.RESOLVED.getTimelineStepIndex());
        assertEquals(1, TicketStatus.REOPENED.getTimelineStepIndex());
    }

    @Test
    public void ticketStatus_transitions_enforcedCorrectly() {
        assertTrue(TicketStatus.PENDING.canTransitionTo(TicketStatus.VERIFIED));
        assertTrue(TicketStatus.VERIFIED.canTransitionTo(TicketStatus.IN_PROGRESS));
        assertTrue(TicketStatus.IN_PROGRESS.canTransitionTo(TicketStatus.RESOLVED));
        assertTrue(TicketStatus.RESOLVED.canTransitionTo(TicketStatus.REOPENED));
        assertFalse(TicketStatus.RESOLVED.canTransitionTo(TicketStatus.PENDING));
    }

    @Test
    public void defectReport_communityVerification_isLimitedToReporterAndSubscribers() {
        DefectReport report = new DefectReport();
        report.setReporterUid("reporter");
        report.setSubscriberUids(java.util.Collections.singletonList("subscriber"));

        assertTrue(report.isCommunityVerifier("reporter"));
        assertTrue(report.isCommunityVerifier("subscriber"));
        assertFalse(report.isCommunityVerifier("other-user"));
        assertFalse(report.isCommunityVerifier(null));
    }

    @Test
    public void defectReport_operationalZeroWaterLoss_formatsRequiredText() {
        DefectReport report = new DefectReport();
        report.setEstimatedLitresPerDay(0d);
        assertEquals("0 L/day (Operational fault, no water loss)", report.getFormattedWaterLoss());

        report.setEstimatedLitresPerDay(-5d);
        assertEquals("0 L/day (Operational fault, no water loss)", report.getFormattedWaterLoss());

        report.setEstimatedLitresPerDay(1200d);
        assertEquals("≈ 1,200 L/day", report.getFormattedWaterLoss());
    }
}
