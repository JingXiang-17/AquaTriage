package com.aquatriage.module4_gamification;

/** One active defect shown as a pin on the campus map. */
public final class MapDefect {

    private final String label;
    private final double latitude;
    private final double longitude;
    private final int litresPerDay;

    public MapDefect(String label, double latitude, double longitude, int litresPerDay) {
        this.label = label;
        this.latitude = latitude;
        this.longitude = longitude;
        this.litresPerDay = litresPerDay;
    }

    public String getLabel() {
        return label;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public int getLitresPerDay() {
        return litresPerDay;
    }
}