package com.aquatriage.module5_flood;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class FloodStore {
    private static final String PREFERENCES = "module5_flood_store";
    private static final String ZONES_KEY = "zones";
    private static final String OBSERVATIONS_KEY = "observations";
    private static final String WEATHER_KEY = "weather";

    private final SharedPreferences preferences;

    FloodStore(Context context) {
        preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }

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
                        item.getInt("radiusMeters")));
            } catch (JSONException | IllegalArgumentException exception) {
                throw new IllegalStateException("Saved flood-zone data is invalid.", exception);
            }
        }
        return zones;
    }

    List<FloodObservation> getObservations() {
        JSONArray jsonObservations = readArray(OBSERVATIONS_KEY);
        List<FloodObservation> observations = new ArrayList<>();
        for (int i = 0; i < jsonObservations.length(); i++) {
            try {
                JSONObject item = jsonObservations.getJSONObject(i);
                observations.add(new FloodObservation(
                        item.getString("id"),
                        item.getString("zoneId"),
                        item.getString("tag"),
                        item.getDouble("latitude"),
                        item.getDouble("longitude"),
                        item.getLong("createdAt")));
            } catch (JSONException | IllegalArgumentException exception) {
                throw new IllegalStateException("Saved flood-observation data is invalid.", exception);
            }
        }
        return observations;
    }

    void addZone(FloodZone zone) {
        JSONArray zones = readArray(ZONES_KEY);
        JSONObject item = new JSONObject();
        try {
            item.put("id", zone.id);
            item.put("name", zone.name);
            item.put("latitude", zone.latitude);
            item.put("longitude", zone.longitude);
            item.put("radiusMeters", zone.radiusMeters);
        } catch (JSONException exception) {
            throw new IllegalStateException("Flood zone could not be encoded.", exception);
        }
        zones.put(item);
        writeArray(ZONES_KEY, zones);
    }

    void addObservation(FloodObservation observation) {
        JSONArray observations = readArray(OBSERVATIONS_KEY);
        JSONObject item = new JSONObject();
        try {
            item.put("id", observation.id);
            item.put("zoneId", observation.zoneId);
            item.put("tag", observation.tag);
            item.put("latitude", observation.latitude);
            item.put("longitude", observation.longitude);
            item.put("createdAt", observation.createdAt);
        } catch (JSONException exception) {
            throw new IllegalStateException("Flood observation could not be encoded.", exception);
        }
        observations.put(item);
        writeArray(OBSERVATIONS_KEY, observations);
    }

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
