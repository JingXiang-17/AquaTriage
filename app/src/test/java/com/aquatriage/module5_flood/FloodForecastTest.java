package com.aquatriage.module5_flood;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class FloodForecastTest {

    private static FloodForecast forecast(double[] mm, int[] percent) {
        return new FloodForecast(mm, percent);
    }

    @Test
    public void readsWorstRainfallAndProbability() {
        FloodForecast forecast = forecast(new double[]{2.0, 12.0, 5.0}, new int[]{40, 90, 60});

        assertEquals(12.0, forecast.worstRainfallMmPerHour(), 0.0001);
        assertEquals(90, forecast.worstProbabilityPercent());
        assertEquals(19.0, forecast.totalRainfallMm(), 0.0001);
    }

    @Test
    public void rejectsMalformedInput() {
        assertThrows(IllegalArgumentException.class,
                () -> forecast(new double[0], new int[0]));
        assertThrows(IllegalArgumentException.class,
                () -> forecast(new double[]{1.0}, new int[]{50, 60}));
        assertThrows(IllegalArgumentException.class,
                () -> forecast(new double[]{-1.0}, new int[]{50}));
    }

    // ---------- Low-lying risk multiplier ----------

    @Test
    public void lowLyingZonesScoreHigherThanFlatZones() {
        FloodZone flat = new FloodZone("flat", "Flat zone", 3.1390, 101.6869, 300, "", false, 0.0);
        FloodZone low = new FloodZone("low", "Low zone", 3.1390, 101.6869, 300, "", true, 8.0);
        FloodForecast forecast = forecast(new double[]{20.0}, new int[]{80});
        // No observations: pure rainfall term
        double flatScore = FloodRiskCalculator.warningScore(flat, forecast,
                Collections.emptyList());
        double lowScore = FloodRiskCalculator.warningScore(low, forecast,
                Collections.emptyList());

        assertEquals(20.0, flatScore, 0.0001);
        assertEquals(30.0, lowScore, 0.0001); // 20 * 1.5 multiplier
    }

    @Test
    public void lowLyingMultiplierCanFlipRiskLevel() {
        FloodZone flat = new FloodZone("flat", "Flat zone", 3.1390, 101.6869, 300, "", false, 0.0);
        FloodZone low = new FloodZone("low", "Low zone", 3.1390, 101.6869, 300, "", true, 8.0);
        // 12 mm forecast: flat = 12 (LOW), low-lying = 18 (ELEVATED)
        FloodForecast forecast = forecast(new double[]{12.0}, new int[]{70});

        assertEquals(FloodRiskCalculator.RiskLevel.LOW,
                FloodRiskCalculator.zoneRiskLevel(flat, forecast, Collections.emptyList()));
        assertEquals(FloodRiskCalculator.RiskLevel.ELEVATED,
                FloodRiskCalculator.zoneRiskLevel(low, forecast, Collections.emptyList()));
    }

    @Test
    public void warningScoreUsesProbabilityWhenRainIsLighter() {
        // 0 mm forecast but 90% probability → probability term (0.9) governs
        FloodZone flat = new FloodZone("flat", "Flat zone", 3.1390, 101.6869, 300, "", false, 0.0);
        FloodForecast forecast = forecast(new double[]{0.0}, new int[]{90});

        assertEquals(0.9, FloodRiskCalculator.warningScore(flat, forecast,
                Collections.emptyList()), 0.0001);
    }

    @Test
    public void warningScoreAddsCrowdDensity() {
        FloodZone zone = new FloodZone("z", "Zone", 3.1390, 101.6869, 300, "", false, 0.0);
        FloodForecast forecast = forecast(new double[]{10.0}, new int[]{50});
        FloodObservation nearby = new FloodObservation("n", "z", "WATER_POOLING",
                3.1390, 101.6878, 1L, 42, "test-device", 1, FloodObservation.Status.PENDING, 0);

        assertEquals(11.0, FloodRiskCalculator.warningScore(zone, forecast,
                Collections.singletonList(nearby)), 0.0001);
    }

    @Test
    public void nullForecastFallsBackToReportsOnly() {
        FloodZone zone = new FloodZone("z", "Zone", 3.1390, 101.6869, 300, "", false, 0.0);
        FloodObservation nearby = new FloodObservation("n", "z", "WATER_POOLING",
                3.1390, 101.6878, 1L, 42, "test-device", 1, FloodObservation.Status.PENDING, 0);

        assertEquals(1.0, FloodRiskCalculator.warningScore(zone, null,
                Collections.singletonList(nearby)), 0.0001);
    }

    // ---------- "Did you mean this place?" ----------

    @Test
    public void nearestLowLyingZoneWithinRadiusIsFound() {
        FloodZone low = new FloodZone("low", "Low zone", 3.1390, 101.6869, 300, "", true, 5.0);
        FloodZone far = new FloodZone("far", "Far low zone", 3.1200, 101.6000, 300, "", true, 5.0);
        // ~90 m north-east of "low"
        double lat = 3.1397, lng = 101.6872;

        FloodZone found = FloodRiskCalculator.nearestLowLyingZone(
                Arrays.asList(low, far), lat, lng, 250.0);
        assertEquals(low.id, found.id);
    }

    @Test
    public void nonLowLyingZonesAreIgnored() {
        FloodZone flat = new FloodZone("flat", "Flat zone", 3.1390, 101.6869, 300, "", false, 0.0);

        assertEquals(null, FloodRiskCalculator.nearestLowLyingZone(
                Collections.singletonList(flat), 3.1390, 101.6869, 250.0));
    }

    @Test
    public void lowLyingZoneOutsideRadiusIsNotFound() {
        FloodZone low = new FloodZone("low", "Low zone", 3.1390, 101.6869, 300, "", true, 5.0);
        // ~340 m away, radius 250 m
        double lat = 3.1390, lng = 101.6925;

        assertEquals(null, FloodRiskCalculator.nearestLowLyingZone(
                Collections.singletonList(low), lat, lng, 250.0));
    }
}
