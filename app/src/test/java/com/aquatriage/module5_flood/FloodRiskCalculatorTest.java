package com.aquatriage.module5_flood;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FloodRiskCalculatorTest {
    @Test
    public void geofenceAcceptsLocationsAtOrInsideTheLimit() {
        FloodZone zone = new FloodZone("zone", "Test zone", 3.1390, 101.6869, 300);
        double longitudeAboutFiftyMetersAway = 101.68735;

        assertTrue(FloodRiskCalculator.isWithinGeofence(
                3.1390, longitudeAboutFiftyMetersAway, zone, 100.0));
        assertFalse(FloodRiskCalculator.isWithinGeofence(
                3.1390, 101.6890, zone, 100.0));
    }

    @Test
    public void countsObservationsInsideTheZoneRadius() {
        FloodZone zone = new FloodZone("zone", "Test zone", 3.1390, 101.6869, 300);
        FloodObservation nearby = new FloodObservation(
                "nearby", "zone", "WATER_POOLING", 3.1390, 101.6878, 1L);
        FloodObservation distant = new FloodObservation(
                "distant", "zone", "DRAIN_OVERFLOW", 3.1390, 101.6910, 2L);

        assertEquals(1, FloodRiskCalculator.countNearbyObservations(
                zone, Arrays.asList(nearby, distant)));
        assertEquals(0, FloodRiskCalculator.countNearbyObservations(
                zone, Collections.emptyList()));
    }

    @Test
    public void calculatesWeightedRainfallAndCrowdScore() {
        assertEquals(8.5,
                FloodRiskCalculator.calculateScore(3.0, 4, 1.5, 1.0), 0.0001);
    }
}
