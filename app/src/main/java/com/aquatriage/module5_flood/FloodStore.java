package com.aquatriage.module5_flood;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Local persistence for Module 5: zones, a cache of Firestore-synced observations,
 * weather readings, and the alert dispatch log. Zones and weather remain local.
 */
final class FloodStore {
    private static final String PREFERENCES = "module5_flood_store_v3";
    private static final String ZONES_KEY = "zones";
    private static final String OBSERVATIONS_KEY = "observations";
    private static final String WEATHER_KEY = "weather";
    private static final String FORECAST_KEY = "forecast";
    private static final String ALERTS_KEY = "alerts";
    private static final String SEEDS_KEY = "seeded";
    private static final String CLOUD_MIGRATED_KEY = "observations_cloud_migrated";

    private final SharedPreferences preferences;
    private final FloodObservationSync observationSync;

    FloodStore(Context context) {
        preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
        seedIfFirstRun();
        observationSync = new FloodObservationSync(context.getApplicationContext(), this);
    }

    void startObservationSync(Runnable onChanged,
                              FloodObservationSync.ErrorListener onError) {
        observationSync.start(onChanged, onError);
    }

    void stopObservationSync() {
        observationSync.stop();
    }

    // ---------- Zones ----------

    List<FloodZone> getZones() {
        JSONArray jsonZones = readArray(ZONES_KEY);
        List<FloodZone> zones = new ArrayList<>();
        for (int i = 0; i < jsonZones.length(); i++) {
            try {
                JSONObject item = jsonZones.getJSONObject(i);
                zones.add(new FloodZone(
                        item.getString("id"),
                        item.getString("name"),
                        item.getDouble("latitude"),
                        item.getDouble("longitude"),
                        item.getInt("radiusMeters"),
                        item.optString("notes", ""),
                        item.optBoolean("lowLying", false),
                        item.optDouble("terrainDepthMeters", 0.0)));
            } catch (JSONException | IllegalArgumentException exception) {
                throw new IllegalStateException("Saved flood-zone data is invalid.", exception);
            }
        }
        return zones;
    }

    FloodZone findZone(String zoneId) {
        for (FloodZone zone : getZones()) {
            if (zone.id.equals(zoneId)) {
                return zone;
            }
        }
        return null;
    }

    void addZone(FloodZone zone) {
        JSONArray zones = readArray(ZONES_KEY);
        zones.put(toJson(zone));
        writeArray(ZONES_KEY, zones);
    }

    // ---------- Observations ----------

    List<FloodObservation> getObservations() {
        JSONArray jsonObservations = readArray(OBSERVATIONS_KEY);
        List<FloodObservation> observations = new ArrayList<>();
        for (int i = 0; i < jsonObservations.length(); i++) {
            try {
                JSONObject item = jsonObservations.getJSONObject(i);
                String reporterName = item.has("reporterName") && !item.isNull("reporterName")
                        ? item.optString("reporterName", null) : null;
                if (reporterName != null && reporterName.isEmpty()) reporterName = null;
                observations.add(new FloodObservation(
                        item.getString("id"),
                        item.getString("zoneId"),
                        item.getString("tag"),
                        item.getDouble("latitude"),
                        item.getDouble("longitude"),
                        item.getLong("createdAt"),
                        item.optDouble("reporterDistanceMeters", 0.0),
                        item.optString("reporterId", null),
                        reporterName,
                        item.optInt("confirmations", 1),
                        FloodObservation.Status.valueOf(item.optString("status", "PENDING")),
                        item.optInt("pointsCredited", 0),
                        item.optString("confirmationSourceId", null)));
            } catch (JSONException | IllegalArgumentException exception) {
                throw new IllegalStateException("Saved flood-observation data is invalid.", exception);
            }
        }
        return observations;
    }

    List<FloodObservation> getObservationsForZone(String zoneId) {
        List<FloodObservation> result = new ArrayList<>();
        for (FloodObservation observation : getObservations()) {
            if (observation.zoneId.equals(zoneId)) {
                result.add(observation);
            }
        }
        return result;
    }

    List<FloodObservation> getObservationsForReporter(String reporterUid) {
        List<FloodObservation> result = new ArrayList<>();
        if (reporterUid == null || reporterUid.trim().isEmpty()) {
            return result;
        }
        for (FloodObservation observation : getObservations()) {
            if (reporterUid.equals(observation.reporterId)) {
                result.add(observation);
            }
        }
        return result;
    }

    void saveObservations(List<FloodObservation> observations) {
        List<FloodObservation> previous = getObservations();
        JSONArray array = new JSONArray();
        for (FloodObservation observation : observations) {
            array.put(toJson(observation));
        }
        writeArray(OBSERVATIONS_KEY, array);
        observationSync.onLocalObservationsChanged(previous, observations);
    }

    void replaceCloudObservations(List<FloodObservation> remoteObservations) {
        Map<String, FloodObservation> merged = new LinkedHashMap<>();
        for (FloodObservation observation : remoteObservations) {
            merged.put(observation.id, observation);
        }
        for (FloodObservation observation : getObservations()) {
            if (observation.id.startsWith("seed-obs-") && !merged.containsKey(observation.id)) {
                merged.put(observation.id, observation);
            }
        }
        JSONArray array = new JSONArray();
        for (FloodObservation observation : merged.values()) {
            array.put(toJson(observation));
        }
        writeArray(OBSERVATIONS_KEY, array);
    }

    boolean observationsMigratedToCloud() {
        return preferences.getBoolean(CLOUD_MIGRATED_KEY, false);
    }

    void markObservationsMigratedToCloud() {
        if (!preferences.edit().putBoolean(CLOUD_MIGRATED_KEY, true).commit()) {
            throw new IllegalStateException(
                    "Flood observations could not be marked as cloud-synced.");
        }
    }

    void addObservation(FloodObservation observation) {
        List<FloodObservation> observations = getObservations();
        observations.add(observation);
        saveObservations(observations);
    }

    /** Hard-deletes one observation by id (user withdraw of a pending tag). */
    boolean removeObservation(String observationId) {
        List<FloodObservation> observations = getObservations();
        boolean removed = false;
        for (int i = observations.size() - 1; i >= 0; i--) {
            if (observations.get(i).id.equals(observationId)) {
                observations.remove(i);
                removed = true;
            }
        }
        if (removed) {
            saveObservations(observations);
        }
        return removed;
    }

    /** Admin verifies one pending tag: confirmed + credits its AquaPoints. */
    boolean confirmObservation(String observationId) {
        List<FloodObservation> observations = getObservations();
        for (int i = 0; i < observations.size(); i++) {
            FloodObservation current = observations.get(i);
            if (current.id.equals(observationId)
                    && current.status == FloodObservation.Status.PENDING) {
                observations.set(i, current.asConfirmed(current.confirmations));
                saveObservations(observations);
                return true;
            }
        }
        return false;
    }

    /** Nearby student confirms one pending observation: confirms it + awards points. */
    boolean confirmObservationByNearbyUser(String observationId, String confirmingUserId) {
        List<FloodObservation> observations = getObservations();
        for (int i = 0; i < observations.size(); i++) {
            FloodObservation current = observations.get(i);
            if (current.id.equals(observationId)
                    && current.status == FloodObservation.Status.PENDING) {
                String sourceId = confirmingUserId != null ? confirmingUserId : "nearby-user";
                observations.set(i, current.asConfirmed(current.confirmations + 1, sourceId));
                saveObservations(observations);
                return true;
            }
        }
        return false;
    }

    /** Marks every pending observation in a zone confirmed (admin validation path). */
    int confirmObservationsForZone(String zoneId) {
        List<FloodObservation> observations = getObservations();
        int confirmed = 0;
        for (int i = 0; i < observations.size(); i++) {
            FloodObservation current = observations.get(i);
            if (current.zoneId.equals(zoneId) && current.status == FloodObservation.Status.PENDING) {
                observations.set(i, current.asConfirmed(current.confirmations));
                confirmed++;
            }
        }
        if (confirmed > 0) {
            saveObservations(observations);
        }
        return confirmed;
    }

    /** Credited points for the signed-in user's own tags (FR-8, +15 each). */
    public int getTotalPointsCredited() {
        String uid = com.aquatriage.General_Module.auth.FirebaseSession.currentUid();
        int total = 0;
        for (FloodObservation observation : getObservations()) {
            if (uid != null && uid.equals(observation.reporterId)) {
                total += observation.pointsCredited;
            }
        }
        return total;
    }

    /** Pending points for the signed-in user's own tags awaiting validation. */
    public int getTotalPointsPending() {
        String uid = com.aquatriage.General_Module.auth.FirebaseSession.currentUid();
        int total = 0;
        for (FloodObservation observation : getObservations()) {
            if (uid != null && uid.equals(observation.reporterId)
                    && observation.status == FloodObservation.Status.PENDING) {
                total += FloodObservation.POINTS_PER_TAG;
            }
        }
        return total;
    }

    // ---------- Admin zone notes (shown in student safety advice) ----------

    private static final String ZONE_NOTES_KEY = "zone_admin_notes";

    /** Admin's advice note for one zone; empty string when never set. */
    String getAdminZoneNote(String zoneId) {
        JSONObject notes = readObject(ZONE_NOTES_KEY);
        return notes.optString(zoneId, "");
    }

    void saveAdminZoneNote(String zoneId, String note) {
        JSONObject notes = readObject(ZONE_NOTES_KEY);
        try {
            if (note == null || note.trim().isEmpty()) {
                notes.remove(zoneId);
            } else {
                notes.put(zoneId, note.trim());
            }
            if (!preferences.edit().putString(ZONE_NOTES_KEY, notes.toString()).commit()) {
                throw new IllegalStateException("Admin note could not be saved on this device.");
            }
            observationSync.saveAdminZoneNoteCloud(zoneId, note);
        } catch (JSONException exception) {
            throw new IllegalStateException("Admin note could not be encoded.", exception);
        }
    }

    void updateAdminZoneNoteFromCloud(String zoneId, String note) {
        JSONObject notes = readObject(ZONE_NOTES_KEY);
        try {
            if (note == null || note.trim().isEmpty()) {
                notes.remove(zoneId);
            } else {
                notes.put(zoneId, note.trim());
            }
            preferences.edit().putString(ZONE_NOTES_KEY, notes.toString()).apply();
        } catch (JSONException ignored) {
        }
    }

    // ---------- Weather ----------

    Map<String, Double> getRainfallByZone() {
        Map<String, Double> rainfall = new HashMap<>();
        JSONObject weather = readObject(WEATHER_KEY);
        for (String zoneId : toList(weather.keys())) {
            JSONObject item = weather.optJSONObject(zoneId);
            if (item != null && item.has("rainfall") && !item.isNull("rainfall")) {
                rainfall.put(zoneId, item.optDouble("rainfall"));
            }
        }
        return rainfall;
    }

    Map<String, String> getWeatherErrorsByZone() {
        Map<String, String> errors = new HashMap<>();
        JSONObject weather = readObject(WEATHER_KEY);
        for (String zoneId : toList(weather.keys())) {
            JSONObject item = weather.optJSONObject(zoneId);
            if (item != null && item.has("error") && !item.isNull("error")) {
                errors.put(zoneId, item.optString("error"));
            }
        }
        return errors;
    }

    // ---------- Forecast ----------

    Map<String, FloodForecast> getForecasts() {
        Map<String, FloodForecast> forecasts = new HashMap<>();
        JSONObject root = readObject(FORECAST_KEY);
        for (String zoneId : toList(root.keys())) {
            JSONObject item = root.optJSONObject(zoneId);
            if (item == null) {
                continue;
            }
            try {
                JSONArray mm = item.getJSONArray("precipitation");
                JSONArray percent = item.getJSONArray("probability");
                double[] rainfall = new double[mm.length()];
                int[] probability = new int[percent.length()];
                for (int i = 0; i < mm.length(); i++) {
                    rainfall[i] = mm.optDouble(i, 0.0);
                    probability[i] = percent.optInt(i, 0);
                }
                if (rainfall.length > 0) {
                    forecasts.put(zoneId, new FloodForecast(rainfall, probability));
                }
            } catch (JSONException | IllegalArgumentException ignored) {
                // skip malformed forecast entries
            }
        }
        return forecasts;
    }

    void saveForecasts(Map<String, FloodForecast> forecasts) {
        JSONObject root = new JSONObject();
        for (Map.Entry<String, FloodForecast> entry : forecasts.entrySet()) {
            JSONObject item = new JSONObject();
            try {
                JSONArray mm = new JSONArray();
                JSONArray percent = new JSONArray();
                for (int i = 0; i < entry.getValue().precipitationPerHour.length; i++) {
                    mm.put(entry.getValue().precipitationPerHour[i]);
                    percent.put(entry.getValue().probabilityPercent[i]);
                }
                item.put("precipitation", mm);
                item.put("probability", percent);
                root.put(entry.getKey(), item);
            } catch (JSONException exception) {
                throw new IllegalStateException("Forecast could not be encoded.", exception);
            }
        }
        if (!preferences.edit().putString(FORECAST_KEY, root.toString()).commit()) {
            throw new IllegalStateException("Forecasts could not be saved on this device.");
        }
    }

    void saveWeatherResults(Map<String, Double> rainfall, Map<String, String> errors) {
        JSONObject weather = new JSONObject();
        for (Map.Entry<String, Double> entry : rainfall.entrySet()) {
            putWeatherValue(weather, entry.getKey(), "rainfall", entry.getValue());
        }
        for (Map.Entry<String, String> entry : errors.entrySet()) {
            putWeatherValue(weather, entry.getKey(), "error", entry.getValue());
        }
        if (!preferences.edit().putString(WEATHER_KEY, weather.toString()).commit()) {
            throw new IllegalStateException("Weather readings could not be saved on this device.");
        }
    }

    // ---------- Alert log (NFR-3 dispatch latency) ----------

    /** One dispatched push alert with its measured dispatch latency. */
    static final class FloodAlert {
        final String zoneId;
        final String zoneName;
        final FloodRiskCalculator.RiskLevel level;
        final long dispatchedAt;
        final long latencyMillis;

        FloodAlert(String zoneId, String zoneName, FloodRiskCalculator.RiskLevel level,
                   long dispatchedAt, long latencyMillis) {
            this.zoneId = zoneId;
            this.zoneName = zoneName;
            this.level = level;
            this.dispatchedAt = dispatchedAt;
            this.latencyMillis = latencyMillis;
        }
    }

    List<FloodAlert> getAlerts() {
        JSONArray jsonAlerts = readArray(ALERTS_KEY);
        List<FloodAlert> alerts = new ArrayList<>();
        for (int i = jsonAlerts.length() - 1; i >= 0; i--) { // newest first
            try {
                JSONObject item = jsonAlerts.getJSONObject(i);
                alerts.add(new FloodAlert(
                        item.getString("zoneId"),
                        item.getString("zoneName"),
                        FloodRiskCalculator.RiskLevel.valueOf(item.getString("level")),
                        item.getLong("dispatchedAt"),
                        item.getLong("latencyMillis")));
            } catch (JSONException | IllegalArgumentException exception) {
                throw new IllegalStateException("Saved flood-alert data is invalid.", exception);
            }
        }
        return alerts;
    }

    void addAlert(FloodAlert alert) {
        JSONArray alerts = readArray(ALERTS_KEY);
        JSONObject item = new JSONObject();
        try {
            item.put("zoneId", alert.zoneId);
            item.put("zoneName", alert.zoneName);
            item.put("level", alert.level.name());
            item.put("dispatchedAt", alert.dispatchedAt);
            item.put("latencyMillis", alert.latencyMillis);
        } catch (JSONException exception) {
            throw new IllegalStateException("Flood alert could not be encoded.", exception);
        }
        alerts.put(item);
        writeArray(ALERTS_KEY, alerts);
    }

    // ---------- Clearing (admin) ----------

    /** Clears the active alert state for a zone by re-checking risk on next refresh. */
    void clearAlertsForZone(String zoneId) {
        JSONArray jsonAlerts = readArray(ALERTS_KEY);
        JSONArray kept = new JSONArray();
        for (int i = 0; i < jsonAlerts.length(); i++) {
            JSONObject item = jsonAlerts.optJSONObject(i);
            if (item != null && !zoneId.equals(item.optString("zoneId"))) {
                kept.put(item);
            }
        }
        writeArray(ALERTS_KEY, kept);
    }

    // ---------- Seed data (DESIGN.md §17.2, 5–10 zones are enough) ----------

    private void seedIfFirstRun() {
        if (preferences.getBoolean(SEEDS_KEY, false)) {
            return;
        }
        List<FloodZone> zones = defaultZones();
        JSONArray jsonZones = new JSONArray();
        for (FloodZone zone : zones) {
            jsonZones.put(toJson(zone));
        }
        List<FloodObservation> observations = defaultObservations(zones);
        JSONArray jsonObservations = new JSONArray();
        for (FloodObservation observation : observations) {
            jsonObservations.put(toJson(observation));
        }
        long now = System.currentTimeMillis();
        List<FloodAlert> alerts = defaultAlerts(now);
        JSONArray jsonAlerts = new JSONArray();
        for (FloodAlert alert : alerts) {
            jsonAlerts.put(alertJson(alert));
        }
        if (preferences.edit()
                .putString(ZONES_KEY, jsonZones.toString())
                .putString(OBSERVATIONS_KEY, jsonObservations.toString())
                .putString(ALERTS_KEY, jsonAlerts.toString())
                .putBoolean(SEEDS_KEY, true)
                .commit()) {
            return;
        }
        throw new IllegalStateException("Flood prototype data could not be seeded.");
    }

    private static List<FloodZone> defaultZones() {
        List<FloodZone> zones = new ArrayList<>();
        zones.add(new FloodZone("zone-01", "Jalan Lingkungan Budi",
                3.1206, 101.6538, 300,
                "Avoid the low-lying road stretch near FSKTM junction. Use the elevated covered walkway until rainfall drops.",
                true, 9.5));
        zones.add(new FloodZone("zone-02", "FSKTM Courtyard",
                3.1220, 101.6546, 300,
                "Water pools at the courtyard drain grates. Use the colonnade walkway on the upper level.", false, 0.0));
        zones.add(new FloodZone("zone-03", "Kolej Kediaman KK10 Gate",
                3.1255, 101.6510, 300,
                "Avoid the gate underpass when rainfall exceeds 20 mm/hr. Use the pedestrian bridge.", false, 0.0));
        zones.add(new FloodZone("zone-04", "Jalan Pantai Baharu",
                3.1178, 101.6600, 300,
                "Flash floods collect at the road dip near the bus stop. Move to higher ground on the shoulder.", false, 0.0));
        zones.add(new FloodZone("zone-05", "Pusat Sukan Field",
                3.1200, 101.6585, 300,
                "Avoid the field track when pooling begins; the surface becomes slippery within minutes.",
                true, 6.0));
        zones.add(new FloodZone("zone-06", "Perpustakaan Utbah Mohamad Ramp",
                3.1216, 101.6570, 300,
                "The library basement ramp floods quickly. Use the main entrance stairs instead.", false, 0.0));
        return zones;
    }

    private static List<FloodObservation> defaultObservations(List<FloodZone> zones) {
        long now = System.currentTimeMillis();
        List<FloodObservation> observations = new ArrayList<>();
        if (zones.size() >= 3) {
            // A confirmed pair inside zone-02 (2+ nearby reports, FR-8)
            observations.add(new FloodObservation("seed-obs-01", zones.get(1).id,
                    FloodObservation.TAG_WATER_POOLING, 3.12197, 101.65462,
                    now - 18 * 60_000L, 18, "seed-device-1", "Ahmad Zaki", 2,
                    FloodObservation.Status.CONFIRMED, FloodObservation.POINTS_PER_TAG, null));
            observations.add(new FloodObservation("seed-obs-02", zones.get(1).id,
                    FloodObservation.TAG_DRAIN_OVERFLOW, 3.12203, 101.65455,
                    now - 16 * 60_000L, 35, "seed-device-2", "Siti Aminah", 2,
                    FloodObservation.Status.CONFIRMED, FloodObservation.POINTS_PER_TAG, null));
            // A pending tag in zone-01 awaiting confirmations or admin validation
            observations.add(new FloodObservation("seed-obs-03", zones.get(0).id,
                    FloodObservation.TAG_DRAIN_OVERFLOW, 3.12062, 101.65376,
                    now - 6 * 60_000L, 6, "seed-device-3", "Lim Wei Hong", 1,
                    FloodObservation.Status.PENDING, 0, null));
        }
        return observations;
    }

    private static List<FloodAlert> defaultAlerts(long now) {
        List<FloodAlert> alerts = new ArrayList<>();
        alerts.add(new FloodAlert("zone-01", "Jalan Lingkungan Budi",
                FloodRiskCalculator.RiskLevel.CRITICAL,
                now - 6 * 60_000L, 14_000L));
        return alerts;
    }

    // ---------- JSON helpers ----------

    private JSONObject toJson(FloodZone zone) {
        JSONObject item = new JSONObject();
        try {
            item.put("id", zone.id);
            item.put("name", zone.name);
            item.put("latitude", zone.latitude);
            item.put("longitude", zone.longitude);
            item.put("radiusMeters", zone.radiusMeters);
            item.put("notes", zone.notes);
            item.put("lowLying", zone.lowLying);
            item.put("terrainDepthMeters", zone.terrainDepthMeters);
        } catch (JSONException exception) {
            throw new IllegalStateException("Flood zone could not be encoded.", exception);
        }
        return item;
    }

    private JSONObject toJson(FloodObservation observation) {
        JSONObject item = new JSONObject();
        try {
            item.put("id", observation.id);
            item.put("zoneId", observation.zoneId);
            item.put("tag", observation.tag);
            item.put("latitude", observation.latitude);
            item.put("longitude", observation.longitude);
            item.put("createdAt", observation.createdAt);
            item.put("reporterDistanceMeters", observation.reporterDistanceMeters);
            if (observation.reporterId != null) {
                item.put("reporterId", observation.reporterId);
            }
            item.put("confirmations", observation.confirmations);
            item.put("status", observation.status.name());
            item.put("pointsCredited", observation.pointsCredited);
            if (observation.confirmationSourceId != null) {
                item.put("confirmationSourceId", observation.confirmationSourceId);
            }
        } catch (JSONException exception) {
            throw new IllegalStateException("Flood observation could not be encoded.", exception);
        }
        return item;
    }

    private JSONObject alertJson(FloodAlert alert) {
        JSONObject item = new JSONObject();
        try {
            item.put("zoneId", alert.zoneId);
            item.put("zoneName", alert.zoneName);
            item.put("level", alert.level.name());
            item.put("dispatchedAt", alert.dispatchedAt);
            item.put("latencyMillis", alert.latencyMillis);
        } catch (JSONException exception) {
            throw new IllegalStateException("Flood alert could not be encoded.", exception);
        }
        return item;
    }

    private JSONArray readArray(String key) {
        String value = preferences.getString(key, "[]");
        try {
            return new JSONArray(value);
        } catch (JSONException exception) {
            throw new IllegalStateException("Saved flood data is unreadable.", exception);
        }
    }

    private void writeArray(String key, JSONArray value) {
        if (!preferences.edit().putString(key, value.toString()).commit()) {
            throw new IllegalStateException("Flood data could not be saved on this device.");
        }
    }

    private JSONObject readObject(String key) {
        String value = preferences.getString(key, "{}");
        try {
            return new JSONObject(value);
        } catch (JSONException exception) {
            throw new IllegalStateException("Saved weather data is unreadable.", exception);
        }
    }

    private void putWeatherValue(JSONObject weather, String zoneId, String key, Object value) {
        JSONObject item = weather.optJSONObject(zoneId);
        if (item == null) {
            item = new JSONObject();
        }
        try {
            item.put(key, value);
            weather.put(zoneId, item);
        } catch (JSONException exception) {
            throw new IllegalStateException("Weather data could not be encoded.", exception);
        }
    }

    private List<String> toList(java.util.Iterator<String> iterator) {
        List<String> values = new ArrayList<>();
        while (iterator.hasNext()) {
            values.add(iterator.next());
        }
        return values;
    }
}
