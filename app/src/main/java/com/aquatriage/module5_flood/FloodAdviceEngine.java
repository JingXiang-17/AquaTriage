package com.aquatriage.module5_flood;

import android.content.Context;

import androidx.annotation.NonNull;

import com.aquatriage.R;

/**
 * Composes per-zone safety advice from live data as short, action-first
 * bullets (max 4, most important first). The bullets are the product of
 * analysing the combined evidence — forecast against flood thresholds, report
 * counts and confirmations, low-lying terrain, and nearby amenities — not a
 * template with numbers dropped in: which factors matter changes with the
 * situation, and each bullet states what to do, then why, then where to go.
 */
final class FloodAdviceEngine {

    private FloodAdviceEngine() {
    }

    /** Inputs gathered before composing the advice text. */
    static final class Inputs {
        final FloodZone zone;
        final FloodForecast forecast;   // nullable
        final int pendingReports;
        final int confirmedReports;
        final FloodNearbyAmenitiesClient.Amenities amenities; // nullable when offline
        /** Admin's note shown as the 4th bullet; nullable/empty when unset. */
        @androidx.annotation.Nullable
        final String adminNote;

        Inputs(FloodZone zone, FloodForecast forecast, int pendingReports,
               int confirmedReports, FloodNearbyAmenitiesClient.Amenities amenities,
               @androidx.annotation.Nullable String adminNote) {
            this.zone = zone;
            this.forecast = forecast;
            this.pendingReports = pendingReports;
            this.confirmedReports = confirmedReports;
            this.amenities = amenities;
            this.adminNote = adminNote;
        }

        /** Risk level implied by the combined evidence (mirrors FR-7 weights). */
        FloodRiskCalculator.RiskLevel riskLevel() {
            double mm = forecast == null ? 0.0 : forecast.worstRainfallMmPerHour();
            if (mm >= FloodRiskCalculator.CRITICAL_THRESHOLD) {
                return FloodRiskCalculator.RiskLevel.CRITICAL;
            }
            if (mm >= FloodRiskCalculator.ELEVATED_THRESHOLD
                    || pendingReports + confirmedReports >= 3
                    || (zone.lowLying && mm > 0)) {
                return FloodRiskCalculator.RiskLevel.ELEVATED;
            }
            return FloodRiskCalculator.RiskLevel.LOW;
        }
    }

    /** Asynchronous composition: amenities fetch runs off the main thread. */
    interface Listener {
        void onAdvice(@NonNull String advice);
    }

    static void composeAsync(Context context, Inputs inputs, Listener listener) {
        Context appContext = context.getApplicationContext();
        new Thread(() -> {
            FloodNearbyAmenitiesClient.Amenities amenities = inputs.amenities;
            if (amenities == null) {
                try {
                    amenities = FloodNearbyAmenitiesClient.fetch(
                            inputs.zone.latitude, inputs.zone.longitude,
                            inputs.zone.radiusMeters);
                } catch (Exception ignored) {
                    amenities = null; // offline: drop the refuge bullet
                }
            }
            FloodNearbyAmenitiesClient.Amenities resolved = amenities;
            android.os.Handler main = new android.os.Handler(
                    android.os.Looper.getMainLooper());
            main.post(() -> listener.onAdvice(compose(appContext, inputs, resolved)));
        }, "m5-advice-compose").start();
    }

    /** Builds max 4 bullets: action first, then why, then refuge, then zone note. */
    private static String compose(Context context, Inputs inputs,
                                  FloodNearbyAmenitiesClient.Amenities amenities) {
        FloodZone zone = inputs.zone;
        FloodRiskCalculator.RiskLevel risk = inputs.riskLevel();
        double mm = inputs.forecast == null ? 0.0 : inputs.forecast.worstRainfallMmPerHour();
        int reports = inputs.pendingReports + inputs.confirmedReports;
        boolean rainExpected = inputs.forecast != null && mm > 0;

        java.util.List<String> bullets = new java.util.ArrayList<>();

        // Bullet 1 — what to do NOW, chosen by the analysed risk
        switch (risk) {
            case CRITICAL:
                bullets.add(context.getString(R.string.m5_advice_action_critical));
                break;
            case ELEVATED:
                bullets.add(context.getString(R.string.m5_advice_action_elevated));
                break;
            default:
                bullets.add(context.getString(R.string.m5_advice_action_low));
                break;
        }

        // Bullet 2 — the single strongest reason behind that verdict.
        // Pick the dominant factor instead of listing every number.
        if (rainExpected && mm >= FloodRiskCalculator.CRITICAL_THRESHOLD) {
            bullets.add(context.getString(R.string.m5_advice_reason_rain_severe, mm));
        } else if (inputs.confirmedReports >= 2) {
            bullets.add(context.getString(R.string.m5_advice_reason_reports_confirmed,
                    inputs.confirmedReports));
        } else if (reports >= 3) {
            bullets.add(context.getString(R.string.m5_advice_reason_reports_many, reports));
        } else if (zone.lowLying && rainExpected) {
            bullets.add(context.getString(R.string.m5_advice_reason_low_lying_rain,
                    zone.terrainDepthMeters));
        } else if (rainExpected && mm >= FloodRiskCalculator.ELEVATED_THRESHOLD) {
            bullets.add(context.getString(R.string.m5_advice_reason_rain_heavy, mm));
        } else {
            bullets.add(context.getString(R.string.m5_advice_reason_quiet, reports));
        }

        // Bullet 3 — escape route based on what OSM says actually exists nearby
        if (amenities != null) {
            if (amenities.shelters > 0) {
                bullets.add(context.getString(R.string.m5_advice_refuge_shelter,
                        amenities.shelters));
            } else if (amenities.coveredWalkways > 0) {
                bullets.add(context.getString(R.string.m5_advice_refuge_walkway,
                        amenities.coveredWalkways));
            } else {
                bullets.add(context.getString(R.string.m5_advice_refuge_none));
            }
        }

        // Bullet 4 (only when there is room) — the admin's note if one was left,
        // otherwise the zone's built-in instruction
        String adminNote = inputs.adminNote == null ? "" : inputs.adminNote.trim();
        if (!adminNote.isEmpty() && bullets.size() < 4) {
            bullets.add(adminNote);
        } else if (!zone.notes.isEmpty() && bullets.size() < 4) {
            bullets.add(zone.notes);
        }
        while (bullets.size() > 4) {
            bullets.remove(bullets.size() - 1);
        }

        StringBuilder text = new StringBuilder();
        for (String bullet : bullets) {
            if (text.length() > 0) {
                text.append("\n");
            }
            text.append("• ").append(bullet);
        }
        return text.toString();
    }
}
