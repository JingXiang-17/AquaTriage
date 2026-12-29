package com.aquatriage.module5_flood;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Counts useful safety amenities near a point from OpenStreetMap via the free
 * Overpass API: shelters (bus stops with roofs, standalone shelters) and
 * covered walkways/arcades. The advice engine uses these counts to say whether
 * shelter is actually available near a flood zone.
 */
final class FloodNearbyAmenitiesClient {

    /** Immutable amenity counts for one zone. */
    static final class Amenities {
        final int shelters;
        final int coveredWalkways;

        Amenities(int shelters, int coveredWalkways) {
            this.shelters = shelters;
            this.coveredWalkways = coveredWalkways;
        }
    }

    private FloodNearbyAmenitiesClient() {
    }

    /**
     * Queries Overpass for shelters and covered walkways within the given
     * radius. Throws IOException on network or parse failure so the caller can
     * fall back to the zone's static notes.
     */
    static Amenities fetch(double latitude, double longitude, double radiusMeters)
            throws IOException {
        int r = (int) Math.round(radiusMeters);
        String query =
                "[out:json][timeout:10];("
                + "node[\"highway\"=\"shelter\"](around:" + r + "," + latitude + "," + longitude + ");"
                + "way[\"highway\"=\"shelter\"](around:" + r + "," + latitude + "," + longitude + ");"
                + "way[\"covered\"=\"yes\"][\"highway\"](around:" + r + "," + latitude + "," + longitude + ");"
                + "way[\"highway\"=\"covered\"](around:" + r + "," + latitude + "," + longitude + ");"
                + ");out skel;";
        String address = "https://overpass-api.de/api/interpreter?data="
                + URLEncoder.encode(query, StandardCharsets.UTF_8.name());

        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(8_000);
        connection.setReadTimeout(15_000);

        try {
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new IOException("Overpass returned HTTP " + code + ".");
            }
            JSONObject root = new JSONObject(readBody(connection.getInputStream()));
            JSONArray elements = root.optJSONArray("elements");
            int shelters = 0;
            int walkways = 0;
            if (elements != null) {
                for (int i = 0; i < elements.length(); i++) {
                    JSONObject element = elements.optJSONObject(i);
                    if (element == null) {
                        continue;
                    }
                    JSONObject tags = element.optJSONObject("tags");
                    boolean isShelter = tags != null && "shelter".equals(tags.optString("highway"));
                    if (isShelter) {
                        shelters++;
                    } else {
                        walkways++; // the remaining matches are covered walkways
                    }
                }
            }
            return new Amenities(shelters, walkways);
        } catch (Exception exception) {
            if (exception instanceof IOException) {
                throw (IOException) exception;
            }
            throw new IOException("Overpass response could not be parsed.", exception);
        } finally {
            connection.disconnect();
        }
    }

    private static String readBody(InputStream inputStream) throws IOException {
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
