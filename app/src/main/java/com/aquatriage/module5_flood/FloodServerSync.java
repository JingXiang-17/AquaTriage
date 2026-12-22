package com.aquatriage.module5_flood;

import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Uploads zone risk inputs to the Cloud Functions server (PRD §5 Phase 3–4):
 * the server computes and stores the hybrid risk, and its Firestore trigger
 * dispatches real FCM alerts to nearby subscribers on a critical breach.
 *
 * The endpoint URL comes from a build config / constants switch: when the
 * server is not deployed, syncing is disabled and the app runs fully local
 * (local high-priority notifications + latency log).
 */
final class FloodServerSync {
    private static final String TAG = "FloodServerSync";

    /**
     * Set to the deployed function URL after `firebase deploy`, e.g.
     * https://asia-southeast1-<project>.cloudfunctions.net/floodRiskSync
     * Empty = local-only mode (no server calls).
     */
    static final String SERVER_URL = "https://us-central1-aquatriage.cloudfunctions.net/floodRiskSync";

    static boolean isServerEnabled() {
        return !SERVER_URL.trim().isEmpty();
    }

    /**
     * Pushes every zone's forecast + observation count to the server.
     * Runs on a background thread; failures are logged, never thrown —
     * the local warning pipeline stays authoritative offline.
     */
    void syncZoneRisk(List<FloodZone> zones, Map<String, FloodForecast> forecasts,
                      List<FloodObservation> observations, String clientId) {
        if (!isServerEnabled() || zones.isEmpty()) {
            return;
        }
        try {
            JSONObject body = new JSONObject();
            body.put("client", clientId == null ? "unknown" : clientId);
            JSONArray array = new JSONArray();
            for (FloodZone zone : zones) {
                JSONObject item = new JSONObject();
                item.put("id", zone.id);
                item.put("name", zone.name);
                item.put("lowLying", zone.lowLying);
                item.put("nearbyTags",
                        FloodRiskCalculator.countNearbyObservations(zone, observations));
                item.put("notes", zone.notes);
                FloodForecast forecast = forecasts.get(zone.id);
                if (forecast != null) {
                    JSONObject forecastJson = new JSONObject();
                    forecastJson.put("worstRainfallMmPerHour", forecast.worstRainfallMmPerHour());
                    forecastJson.put("worstProbabilityPercent", forecast.worstProbabilityPercent());
                    item.put("forecast", forecastJson);
                }
                array.put(item);
            }
            body.put("zones", array);
            post(body.toString());
            Log.d(TAG, "Zone risk synced to server (" + zones.size() + " zones).");
        } catch (IOException | org.json.JSONException exception) {
            Log.w(TAG, "Server sync failed (app stays local): " + exception.getMessage());
        }
    }

    private void post(String jsonBody) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(SERVER_URL).openConnection();
        connection.setRequestMethod("POST");
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setConnectTimeout(5_000);
        connection.setReadTimeout(10_000);
        connection.setDoOutput(true);
        try (OutputStream output = connection.getOutputStream()) {
            output.write(jsonBody.getBytes(StandardCharsets.UTF_8));
        }
        try {
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new IOException("Server returned HTTP " + code + ".");
            }
            readBody(connection.getInputStream());
        } finally {
            connection.disconnect();
        }
    }

    private String readBody(InputStream inputStream) throws IOException {
        StringBuilder body = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                body.append(line);
            }
        }
        return body.toString();
    }
}
