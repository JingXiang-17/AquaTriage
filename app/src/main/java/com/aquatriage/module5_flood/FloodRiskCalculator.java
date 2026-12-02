package com.aquatriage.module5_flood;

import java.util.List;

public final class FloodRiskCalculator {
    private static final double EARTH_RADIUS_METERS = 6_371_000.0;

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
}
