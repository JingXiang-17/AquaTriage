package com.aquatriage.module5_flood;

import java.util.UUID;

public final class FloodZone {
    public final String id;
    public final String name;
    public final double latitude;
    public final double longitude;
    public final int radiusMeters;

    public FloodZone(String id, String name, double latitude, double longitude, int radiusMeters) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("Zone ID is required.");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Zone name is required.");
        }
        if (!isValidCoordinate(latitude, longitude)) {
            throw new IllegalArgumentException("Enter valid latitude and longitude coordinates.");
        }
        if (radiusMeters <= 0) {
            throw new IllegalArgumentException("Zone radius must be greater than zero.");
        }
        this.id = id;
        this.name = name.trim();
        this.latitude = latitude;
        this.longitude = longitude;
        this.radiusMeters = radiusMeters;
    }

    public static FloodZone create(String name, double latitude, double longitude, int radiusMeters) {
        return new FloodZone(UUID.randomUUID().toString(), name, latitude, longitude, radiusMeters);
    }

    private static boolean isValidCoordinate(double latitude, double longitude) {
        return Double.isFinite(latitude)
                && Double.isFinite(longitude)
                && latitude >= -90.0
                && latitude <= 90.0
                && longitude >= -180.0
                && longitude <= 180.0;
    }
}
