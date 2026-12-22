package com.aquatriage.module5_flood;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FloodObservationTest {

    @Test
    public void createPendingStartsUncredited() {
        FloodZone zone = new FloodZone("zone", "Test zone", 3.1390, 101.6869, 300, "", false, 0.0);
        FloodObservation observation = FloodObservation.createPending(
                zone, FloodObservation.TAG_WATER_POOLING, 3.1390, 101.6870, 1000L, 18.0);

        assertEquals(FloodObservation.Status.PENDING, observation.status);
        assertEquals(0, observation.pointsCredited);
        assertFalse(observation.isConfirmed());
    }

    @Test
    public void adminValidationCreditsPoints() {
        FloodZone zone = new FloodZone("zone", "Test zone", 3.1390, 101.6869, 300, "", false, 0.0);
        FloodObservation observation = FloodObservation.createPending(
                zone, FloodObservation.TAG_DRAIN_OVERFLOW, 3.1390, 101.6870, 1000L, 18.0);

        FloodObservation confirmed = observation.asConfirmed(1);

        assertTrue(confirmed.isConfirmed());
        assertEquals(FloodObservation.POINTS_PER_TAG, confirmed.pointsCredited);
        assertEquals(2, confirmed.confirmations);
    }

    @Test
    public void twoNearbyReportsAutoConfirm() {
        FloodZone zone = new FloodZone("zone", "Test zone", 3.1390, 101.6869, 300, "", false, 0.0);
        FloodObservation first = FloodObservation.createPending(
                zone, FloodObservation.TAG_WATER_POOLING, 3.1390, 101.6870, 1000L, 18.0);
        // ~12 m away from the first report — within the 100 m confirmation radius
        FloodObservation second = FloodObservation.createPending(
                zone, FloodObservation.TAG_DRAIN_OVERFLOW, 3.1390, 101.68715, 2000L, 30.0);

        List<FloodObservation> confirmed = FloodObservation.confirmNearby(
                Arrays.asList(first, second));

        for (FloodObservation observation : confirmed) {
            assertTrue("2+ nearby reports must confirm a pending tag", observation.isConfirmed());
            assertEquals(FloodObservation.POINTS_PER_TAG, observation.pointsCredited);
        }
    }

    @Test
    public void isolatedReportStaysPending() {
        FloodZone zone = new FloodZone("zone", "Test zone", 3.1390, 101.6869, 300, "", false, 0.0);
        // ~250 m away from anything else — no neighbour within 100 m
        FloodObservation isolated = FloodObservation.createPending(
                zone, FloodObservation.TAG_WATER_POOLING, 3.1390, 101.6905, 1000L, 18.0);

        List<FloodObservation> result = FloodObservation.confirmNearby(
                Collections.singletonList(isolated));

        assertFalse(result.get(0).isConfirmed());
        assertEquals(0, result.get(0).pointsCredited);
    }

    @Test
    public void confirmNearbyDoesNotMutateInput() {
        FloodZone zone = new FloodZone("zone", "Test zone", 3.1390, 101.6869, 300, "", false, 0.0);
        FloodObservation first = FloodObservation.createPending(
                zone, FloodObservation.TAG_WATER_POOLING, 3.1390, 101.6870, 1000L, 18.0);
        FloodObservation second = FloodObservation.createPending(
                zone, FloodObservation.TAG_WATER_POOLING, 3.1390, 101.6871, 2000L, 30.0);
        List<FloodObservation> input = Arrays.asList(first, second);

        FloodObservation.confirmNearby(input);

        assertEquals(FloodObservation.Status.PENDING, input.get(0).status);
        assertEquals(FloodObservation.Status.PENDING, input.get(1).status);
    }
}
