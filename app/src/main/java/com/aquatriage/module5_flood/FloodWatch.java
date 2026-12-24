package com.aquatriage.module5_flood;

import android.content.Context;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Public read-only façade over {@link FloodStore} so the app shell (Home
 * Flood Watch card, admin Map tab) can read zone risk without touching
 * Module 5 internals. All calls are cheap, local SharedPreferences reads.
 */
public final class FloodWatch {
    private final FloodStore store;

    public FloodWatch(Context context) {
        this.store = new FloodStore(context.getApplicationContext());
    }

    /** All configured zones, in registration order. */
    public List<FloodZone> zones() {
        return store.getZones();
    }

    /** Per-zone risk level computed by the hybrid engine (FR-7). */
    public Map<String, FloodRiskCalculator.RiskLevel> riskByZone() {
        Map<String, FloodRiskCalculator.RiskLevel> risk = new HashMap<>();
        computeZoneRisk(store, risk);
        return risk;
    }

    /** Highest risk currently present in any zone, LOW if there are no zones. */
    public FloodRiskCalculator.RiskLevel highestRisk() {
        Map<String, FloodRiskCalculator.RiskLevel> risk = riskByZone();
        FloodRiskCalculator.RiskLevel highest = FloodRiskCalculator.RiskLevel.LOW;
        for (FloodRiskCalculator.RiskLevel level : risk.values()) {
            // ordinal order LOW < ELEVATED < CRITICAL
            if (level.ordinal() > highest.ordinal()) {
                highest = level;
            }
        }
        return highest;
    }

    /** AquaPoints already credited for confirmed flood tags (FR-8, +15 each). */
    public int creditedTagPoints() {
        return store.getTotalPointsCredited();
    }

    /** AquaPoints pending admin validation or a second nearby confirmation. */
    public int pendingTagPoints() {
        return store.getTotalPointsPending();
    }

    static void computeZoneRisk(FloodStore store,
                                Map<String, FloodRiskCalculator.RiskLevel> out) {
        List<FloodZone> zones = store.getZones();
        List<FloodObservation> observations = store.getObservations();
        Map<String, FloodForecast> forecasts = store.getForecasts();
        for (FloodZone zone : zones) {
            out.put(zone.id, FloodRiskCalculator.zoneRiskLevel(
                    zone, forecasts.get(zone.id), observations));
        }
    }
}
