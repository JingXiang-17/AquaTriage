package com.aquatriage.module5_flood;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FloodObservationTest {

    private FloodZone zone() {
        return new FloodZone("zone", "Test zone", 3.1390, 101.6869, 300, "", false, 0.0);
    }

    @Test
    public void createPendingStartsUncredited() {
        FloodObservation observation = FloodObservation.createPending(
                zone(), FloodObservation.TAG_WATER_POOLING, 3.1390, 101.6870, 1000L, 18.0,
                "device-1");

        assertEquals(FloodObservation.Status.PENDING, observation.status);
        assertEquals(0, observation.pointsCredited);
        assertFalse(observation.isConfirmed());
    }

    @Test
    public void adminValidationCreditsPoints() {
        FloodObservation observation = FloodObservation.createPending(
                zone(), FloodObservation.TAG_DRAIN_OVERFLOW, 3.1390, 101.6870, 1000L, 18.0,
                "device-1");

        FloodObservation confirmed = observation.asConfirmed(1);

        assertTrue(confirmed.isConfirmed());
        assertEquals(FloodObservation.POINTS_PER_TAG, confirmed.pointsCredited);
        assertEquals(2, confirmed.confirmations);
    }

    @Test
    public void twoNearbyReportsAutoConfirm() {
        FloodZone zone = zone();
        FloodObservation first = FloodObservation.createPending(
                zone, FloodObservation.TAG_WATER_POOLING, 3.1390, 101.6870, 1000L, 18.0,
                "device-1");
        // ~12 m away from the first report — within the 100 m confirmation radius
        FloodObservation second = FloodObservation.createPending(
                zone, FloodObservation.TAG_DRAIN_OVERFLOW, 3.1390, 101.68715, 2000L, 30.0,
                "device-2");

        List<FloodObservation> confirmed = FloodObservation.confirmNearby(
                Arrays.asList(first, second));

        for (FloodObservation observation : confirmed) {
            assertTrue("2+ nearby reports must confirm a pending tag", observation.isConfirmed());
            assertEquals(FloodObservation.POINTS_PER_TAG, observation.pointsCredited);
            assertEquals(2, observation.confirmations);
            assertTrue(observation.confirmationSourceId != null);
            assertFalse(observation.id.equals(observation.confirmationSourceId));
        }
    }

    @Test
    public void seededDemoTagsCannotConfirmRealReports() {
        FloodZone zone = zone();
        FloodObservation seed = new FloodObservation("seed-obs-01", zone.id,
                FloodObservation.TAG_WATER_POOLING, 3.1390, 101.6870, 1000L,
                18.0, "seed-device", 2, FloodObservation.Status.CONFIRMED,
                FloodObservation.POINTS_PER_TAG);
        FloodObservation report = FloodObservation.createPending(
                zone, FloodObservation.TAG_DRAIN_OVERFLOW, 3.1390, 101.68705,
                2000L, 18.0, "student-1");

        List<FloodObservation> result = FloodObservation.confirmNearby(
                Arrays.asList(seed, report));

        assertFalse(result.get(1).isConfirmed());
    }

    @Test
    public void sameReporterNearbyDoesNotSelfConfirm() {
        FloodZone zone = zone();
        FloodObservation first = FloodObservation.createPending(
                zone, FloodObservation.TAG_WATER_POOLING, 3.1390, 101.6870, 1000L, 18.0,
                "device-1");
        // Same device taps again right next to its own first tag
        FloodObservation second = FloodObservation.createPending(
                zone, FloodObservation.TAG_WATER_POOLING, 3.1390, 101.68705, 2000L, 18.0,
                "device-1");

        List<FloodObservation> result = FloodObservation.confirmNearby(
                Arrays.asList(first, second));

        for (FloodObservation observation : result) {
            assertFalse("One person must not confirm their own tag", observation.isConfirmed());
            assertEquals(0, observation.pointsCredited);
        }
    }

    @Test
    public void legacyObservationsWithoutReporterIdStillConfirm() {
        FloodZone zone = zone();
        FloodObservation first = FloodObservation.createPending(
                zone, FloodObservation.TAG_WATER_POOLING, 3.1390, 101.6870, 1000L, 18.0, null);
        FloodObservation second = FloodObservation.createPending(
                zone, FloodObservation.TAG_DRAIN_OVERFLOW, 3.1390, 101.68715, 2000L, 30.0, null);

        List<FloodObservation> confirmed = FloodObservation.confirmNearby(
                Arrays.asList(first, second));

        for (FloodObservation observation : confirmed) {
            assertTrue("Legacy data keeps the old confirm-any-neighbour rule",
                    observation.isConfirmed());
        }
    }

    @Test
    public void isolatedReportStaysPending() {
        // ~250 m away from anything else — no neighbour within 100 m
        FloodObservation isolated = FloodObservation.createPending(
                zone(), FloodObservation.TAG_WATER_POOLING, 3.1390, 101.6905, 1000L, 18.0,
                "device-1");

        List<FloodObservation> result = FloodObservation.confirmNearby(
                Collections.singletonList(isolated));

        assertFalse(result.get(0).isConfirmed());
        assertEquals(0, result.get(0).pointsCredited);
    }

    @Test
    public void confirmNearbyDoesNotMutateInput() {
        FloodZone zone = zone();
        FloodObservation first = FloodObservation.createPending(
                zone, FloodObservation.TAG_WATER_POOLING, 3.1390, 101.6870, 1000L, 18.0,
                "device-1");
        FloodObservation second = FloodObservation.createPending(
                zone, FloodObservation.TAG_WATER_POOLING, 3.1390, 101.6871, 2000L, 30.0,
                "device-2");
        List<FloodObservation> input = Arrays.asList(first, second);

        FloodObservation.confirmNearby(input);

        assertEquals(FloodObservation.Status.PENDING, input.get(0).status);
        assertEquals(FloodObservation.Status.PENDING, input.get(1).status);
    }

    @Test
    public void pendingDeleteRetryRequiresCurrentReporterAndPendingStatus() {
        assertTrue(FloodObservationSync.mayDeletePendingObservation(
                "student-1", "student-1", "PENDING"));
        assertFalse(FloodObservationSync.mayDeletePendingObservation(
                "student-2", "student-1", "PENDING"));
        assertFalse(FloodObservationSync.mayDeletePendingObservation(
                "student-1", "student-1", "CONFIRMED"));
        assertFalse(FloodObservationSync.mayDeletePendingObservation(
                null, "student-1", "PENDING"));
    }
}
