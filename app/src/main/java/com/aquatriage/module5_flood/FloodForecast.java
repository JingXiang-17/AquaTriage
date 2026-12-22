package com.aquatriage.module5_flood;

/** Hourly precipitation forecast for the next few hours at a zone. */
public final class FloodForecast {
    /** Millimetres per hour of rain, one entry per forecast hour. */
    public final double[] precipitationPerHour;
    /** Precipitation probability percent, one entry per forecast hour. */
    public final int[] probabilityPercent;

    public FloodForecast(double[] precipitationPerHour, int[] probabilityPercent) {
        if (precipitationPerHour == null || probabilityPercent == null
                || precipitationPerHour.length != probabilityPercent.length
                || precipitationPerHour.length == 0) {
            throw new IllegalArgumentException(
                    "Forecast arrays must be non-null, non-empty and equal length.");
        }
        for (double mm : precipitationPerHour) {
            if (!Double.isFinite(mm) || mm < 0.0) {
                throw new IllegalArgumentException(
                        "Forecast precipitation must be finite and non-negative.");
            }
        }
        this.precipitationPerHour = precipitationPerHour;
        this.probabilityPercent = probabilityPercent;
    }

    /** Worst rainfall rate forecast in the window (mm/hr). */
    public double worstRainfallMmPerHour() {
        double worst = 0.0;
        for (double mm : precipitationPerHour) {
            worst = Math.max(worst, mm);
        }
        return worst;
    }

    /** Highest precipitation probability in the window (0–100). */
    public int worstProbabilityPercent() {
        int worst = 0;
        for (int percent : probabilityPercent) {
            worst = Math.max(worst, percent);
        }
        return worst;
    }

    /** Total rainfall across the forecast window (mm). */
    public double totalRainfallMm() {
        double total = 0.0;
        for (double mm : precipitationPerHour) {
            total += mm;
        }
        return total;
    }
}
