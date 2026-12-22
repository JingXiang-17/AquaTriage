package com.aquatriage.module5_flood;

import java.util.List;

/**
 * Hybrid risk engine (FR-7): rainfall forecast + crowd report density, with a
 * terrain boost for low-lying zones where rain physically accumulates.
 */
public final class FloodRiskCalculator {
    private static final double EARTH_RADIUS_METERS = 6_371_000.0;

    /** Prototype weights: uncalibrated, demonstration only (PRD risk formula). */
    public static final double RAINFALL_WEIGHT = 1.0;
    public static final double REPORT_WEIGHT = 1.0;

    /**
     * Low-lying zones get their rainfall term multiplied — the same rain
     * produces a higher flash-flood risk where water pools.
     */
    public static final double LOW_LYING_MULTIPLIER = 1.5;

    /** §15 risk-level thresholds on the weighted hybrid score. */
    public static final double ELEVATED_THRESHOLD = 15.0;
    public static final double CRITICAL_THRESHOLD = 30.0;

    /** Risk levels from DESIGN.md §15, always paired icon + text + colour. */
    public enum RiskLevel {
        LOW, ELEVATED, CRITICAL
    }

    private FloodRiskCalculator() {
    }

    public static double distanceMeters(double latitude1, double longitude1,
                                        double latitude2, double longitude2) {
        double lat1 = Math.toRadians(latitude1);
        double lat2 = Math.toRadians(latitude2);
        double deltaLat = Math.toRadians(latitude2 - latitude1);
        double deltaLon = Math.toRadians(longitude2 - longitude1);
        double haversine = Math.sin(deltaLat / 2.0) * Math.sin(deltaLat / 2.0)
                + Math.cos(lat1) * Math.cos(lat2)
                * Math.sin(deltaLon / 2.0) * Math.sin(deltaLon / 2.0);
        double boundedHaversine = Math.min(1.0, Math.max(0.0, haversine));
        return 2.0 * EARTH_RADIUS_METERS
                * Math.atan2(Math.sqrt(boundedHaversine), Math.sqrt(1.0 - boundedHaversine));
    }

    public static boolean isWithinGeofence(double latitude, double longitude,
                                           FloodZone zone, double radiusMeters) {
        return distanceMeters(latitude, longitude, zone.latitude, zone.longitude) <= radiusMeters;
    }

    public static int countNearbyObservations(FloodZone zone,
                                              List<FloodObservation> observations) {
        int count = 0;
        for (FloodObservation observation : observations) {
            if (distanceMeters(zone.latitude, zone.longitude,
                    observation.latitude, observation.longitude) <= zone.radiusMeters) {
                count++;
            }
        }
        return count;
    }

    public static double calculateScore(double rainfallMmPerHour, int nearbyReportCount,
                                        double rainfallWeight, double reportWeight) {
        if (!Double.isFinite(rainfallMmPerHour) || rainfallMmPerHour < 0.0
                || nearbyReportCount < 0
                || !Double.isFinite(rainfallWeight) || rainfallWeight < 0.0
                || !Double.isFinite(reportWeight) || reportWeight < 0.0) {
            throw new IllegalArgumentException("Risk score inputs must be finite and non-negative.");
        }
        return rainfallWeight * rainfallMmPerHour + reportWeight * nearbyReportCount;
    }

    /** Hybrid score with the prototype weights applied. */
    public static double hybridScore(double rainfallMmPerHour, int nearbyReportCount) {
        return calculateScore(rainfallMmPerHour, nearbyReportCount,
                RAINFALL_WEIGHT, REPORT_WEIGHT);
    }

    /** Maps a hybrid score to a §15 risk level. */
    public static RiskLevel riskLevelFor(double score) {
        if (!Double.isFinite(score) || score < 0.0) {
            throw new IllegalArgumentException("Risk score must be finite and non-negative.");
        }
        if (score >= CRITICAL_THRESHOLD) {
            return RiskLevel.CRITICAL;
        }
        if (score >= ELEVATED_THRESHOLD) {
            return RiskLevel.ELEVATED;
        }
        return RiskLevel.LOW;
    }

    /**
     * Warning score for one zone: worst forecast rainfall (falls harder = riskier)
     * plus crowd report density, with the low-lying terrain boost on the rain term.
     */
    public static double warningScore(FloodZone zone, FloodForecast forecast,
                                      List<FloodObservation> observations) {
        if (forecast == null) {
            return hybridScore(0.0, countNearbyObservations(zone, observations));
        }
        double rainfall = Math.max(forecast.worstRainfallMmPerHour(),
                forecast.worstProbabilityPercent() / 100.0);
        double rainfallWeight = RAINFALL_WEIGHT
                * (zone.lowLying ? LOW_LYING_MULTIPLIER : 1.0);
        return rainfallWeight * rainfall
                + REPORT_WEIGHT * countNearbyObservations(zone, observations);
    }

    /** Risk level for a zone given its forecast and observations. */
    public static RiskLevel zoneRiskLevel(FloodZone zone, FloodForecast forecast,
                                          List<FloodObservation> observations) {
        return riskLevelFor(warningScore(zone, forecast, observations));
    }

    /**
     * The nearest low-lying zone to a report point, when it is within
     * {@code radiusMeters} and closer than the current target by a factor —
     * used for the "did you mean this place?" nudge.
     */
    public static FloodZone nearestLowLyingZone(List<FloodZone> zones,
                                                double latitude, double longitude,
                                                double withinMeters) {
        FloodZone nearest = null;
        double nearestDistance = withinMeters;
        for (FloodZone zone : zones) {
            if (!zone.lowLying) {
                continue;
            }
            double distance = distanceMeters(latitude, longitude,
                    zone.latitude, zone.longitude);
            if (distance <= nearestDistance) {
                nearest = zone;
                nearestDistance = distance;
            }
        }
        return nearest;
    }
}
