package com.aquatriage.module5_flood;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class FloodRiskCalculatorTest {
    private static FloodZone zone() {
        return new FloodZone("zone", "Test zone", 3.1390, 101.6869, 300, "Advice", false, 0.0);
    }

    @Test
    public void geofenceAcceptsLocationsAtOrInsideTheLimit() {
        FloodZone zone = zone();
        double longitudeAboutFiftyMetersAway = 101.68735;

        assertTrue(FloodRiskCalculator.isWithinGeofence(
                3.1390, longitudeAboutFiftyMetersAway, zone, 100.0));
        assertFalse(FloodRiskCalculator.isWithinGeofence(
                3.1390, 101.6890, zone, 100.0));
    }

    @Test
    public void geofenceAcceptsTheExactBoundary() {
        FloodZone zone = zone();
        // ~100 m east of the zone centre: 0.000898 * cos(3.139) degrees longitude
        double exactlyHundredMeters = 101.6869 + 0.000898;

        assertTrue(FloodRiskCalculator.isWithinGeofence(
                3.1390, exactlyHundredMeters, zone, 100.0));
    }

    @Test
    public void countsObservationsInsideTheZoneRadius() {
        FloodZone zone = zone();
        FloodObservation nearby = new FloodObservation(
                "nearby", "zone", "WATER_POOLING", 3.1390, 101.6878, 1L, 42, "test-device", 1,
                FloodObservation.Status.PENDING, 0);
        FloodObservation distant = new FloodObservation(
                "distant", "zone", "DRAIN_OVERFLOW", 3.1390, 101.6910, 2L, 200, "test-device", 1,
                FloodObservation.Status.PENDING, 0);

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

    @Test
    public void rejectsInvalidScoreInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> FloodRiskCalculator.calculateScore(-1.0, 0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class,
                () -> FloodRiskCalculator.calculateScore(0.0, -2, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class,
                () -> FloodRiskCalculator.calculateScore(Double.NaN, 0, 1.0, 1.0));
    }

    @Test
    public void classifiesRiskLevelsAtTheThresholds() {
        assertEquals(FloodRiskCalculator.RiskLevel.LOW,
                FloodRiskCalculator.riskLevelFor(0.0));
        assertEquals(FloodRiskCalculator.RiskLevel.LOW,
                FloodRiskCalculator.riskLevelFor(14.9));
        assertEquals(FloodRiskCalculator.RiskLevel.ELEVATED,
                FloodRiskCalculator.riskLevelFor(15.0));
        assertEquals(FloodRiskCalculator.RiskLevel.ELEVATED,
                FloodRiskCalculator.riskLevelFor(29.9));
        assertEquals(FloodRiskCalculator.RiskLevel.CRITICAL,
                FloodRiskCalculator.riskLevelFor(30.0));
        assertEquals(FloodRiskCalculator.RiskLevel.CRITICAL,
                FloodRiskCalculator.riskLevelFor(38.0));
    }

    @Test
    public void hybridScoreUsesThePrototypeWeights() {
        assertEquals(42.0, FloodRiskCalculator.hybridScore(38.0, 4), 0.0001);
    }

    @Test
    public void zoneRiskLevelCombinesForecastAndTags() {
        FloodZone zone = zone();
        FloodObservation inside = new FloodObservation(
                "inside", "zone", "WATER_POOLING", 3.1390, 101.6878, 1L, 42, "test-device", 1,
                FloodObservation.Status.PENDING, 0);
        List<FloodObservation> observations = Collections.singletonList(inside);

        // 10 mm/hr forecast + 1 tag = 11 → LOW
        FloodForecast low = new FloodForecast(new double[]{10.0}, new int[]{30});
        assertEquals(FloodRiskCalculator.RiskLevel.LOW,
                FloodRiskCalculator.zoneRiskLevel(zone, low, observations));
        // 28 mm/hr forecast + 1 tag = 29 → ELEVATED
        FloodForecast elevated = new FloodForecast(new double[]{28.0}, new int[]{60});
        assertEquals(FloodRiskCalculator.RiskLevel.ELEVATED,
                FloodRiskCalculator.zoneRiskLevel(zone, elevated, observations));
        // 38 mm/hr forecast + 1 tag = 39 → CRITICAL
        FloodForecast critical = new FloodForecast(new double[]{38.0}, new int[]{90});
        assertEquals(FloodRiskCalculator.RiskLevel.CRITICAL,
                FloodRiskCalculator.zoneRiskLevel(zone, critical, observations));
    }
}
