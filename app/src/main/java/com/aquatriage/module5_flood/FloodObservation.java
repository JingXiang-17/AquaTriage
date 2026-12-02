package com.aquatriage.module5_flood;

import java.util.UUID;

public final class FloodObservation {
    public final String id;
    public final String zoneId;
    public final String tag;
    public final double latitude;
    public final double longitude;
    public final long createdAt;

    public FloodObservation(String id, String zoneId, String tag, double latitude,
                            double longitude, long createdAt) {
        if (id == null || id.trim().isEmpty()
                || zoneId == null || zoneId.trim().isEmpty()
                || tag == null || tag.trim().isEmpty()) {
            throw new IllegalArgumentException("Observation fields are required.");
        }
        this.id = id;
        this.zoneId = zoneId;
        this.tag = tag;
        this.latitude = latitude;
        this.longitude = longitude;
        this.createdAt = createdAt;
    }

    public static FloodObservation create(FloodZone zone, String tag, double latitude,
                                          double longitude, long createdAt) {
        return new FloodObservation(UUID.randomUUID().toString(), zone.id, tag,
                latitude, longitude, createdAt);
    }
}
