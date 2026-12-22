package com.aquatriage.module5_flood;

import java.util.UUID;

/** A circular flood zone (DESIGN.md §16: circles now, polygons later). */
public final class FloodZone {
    public final String id;
    public final String name;
    public final double latitude;
    public final double longitude;
    public final int radiusMeters;
    /** Safety advice shown on alerts and the zone detail screen (§17.2 notes). */
    public final String notes;
    /**
     * True when terrain data (or survey) marks this spot as low-lying — rain
     * accumulates there, so its rainfall weight is boosted in the risk score.
     */
    public final boolean lowLying;
    /** Terrain depth below the campus median, when known (0 otherwise). */
    public final double terrainDepthMeters;

    public FloodZone(String id, String name, double latitude, double longitude,
                     int radiusMeters, String notes, boolean lowLying,
                     double terrainDepthMeters) {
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
        this.notes = notes == null ? "" : notes.trim();
        this.lowLying = lowLying;
        this.terrainDepthMeters = Math.max(0.0, terrainDepthMeters);
    }

    public static FloodZone create(String name, double latitude, double longitude,
                                   int radiusMeters, String notes) {
        return new FloodZone(UUID.randomUUID().toString(), name, latitude, longitude,
                radiusMeters, notes, false, 0.0);
    }

    public static FloodZone createLowLying(String name, double latitude, double longitude,
                                           int radiusMeters, String notes,
                                           double terrainDepthMeters) {
        return new FloodZone(UUID.randomUUID().toString(), name, latitude, longitude,
                radiusMeters, notes, true, terrainDepthMeters);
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
