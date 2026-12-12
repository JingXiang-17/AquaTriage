package com.aquatriage.module4_gamification;

/** A flood risk zone drawn as a circle on the campus map (DESIGN.md §16: circles now, polygons later). */
public final class FloodZoneCircle {

    /** Risk levels from DESIGN.md §15. */
    public enum Risk {
        LOW,
        ELEVATED,
        CRITICAL
    }

    private final String name;
    private final double latitude;
    private final double longitude;
    private final int radiusMetres;
    private final Risk risk;

    public FloodZoneCircle(String name, double latitude, double longitude, int radiusMetres, Risk risk) {
        this.name = name;
        this.latitude = latitude;
        this.longitude = longitude;
        this.radiusMetres = radiusMetres;
        this.risk = risk;
    }

    public String getName() {
        return name;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public int getRadiusMetres() {
        return radiusMetres;
    }

    public Risk getRisk() {
        return risk;
    }
}