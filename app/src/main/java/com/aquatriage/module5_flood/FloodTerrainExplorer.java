package com.aquatriage.module5_flood;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Finds low-lying spots where rain accumulates, using free SRTM elevation data
 * from opentopodata.org (no API key, 1 call/sec rate limit, 100 locations per
 * request). A grid of elevations over the campus is scanned for local minima
 * and points well below the campus median — no manual surveying needed.
 */
final class FloodTerrainExplorer {

    /** One elevation sample on the campus grid. */
    static final class ElevationPoint {
        final double latitude;
        final double longitude;
        final double elevationMeters;

        ElevationPoint(double latitude, double longitude, double elevationMeters) {
            this.latitude = latitude;
            this.longitude = longitude;
            this.elevationMeters = elevationMeters;
        }
    }

    /** A suggested low-lying zone with the data that justified it. */
    static final class LowSpot {
        final double latitude;
        final double longitude;
        final double elevationMeters;
        /** How many metres below the campus median elevation. */
        final double depthBelowMedian;

        LowSpot(double latitude, double longitude, double elevationMeters,
                double depthBelowMedian) {
            this.latitude = latitude;
            this.longitude = longitude;
            this.elevationMeters = elevationMeters;
            this.depthBelowMedian = depthBelowMedian;
        }
    }

    /**
     * Samples an {@code n x n} grid over the campus bounding box and returns the
     * low spots, deepest first. At most {@code maxSuggestions} are returned.
     */
    List<LowSpot> findLowSpots(double centerLatitude, double centerLongitude,
                               double spanDegrees, int gridN, int maxSuggestions)
            throws IOException {
        double half = spanDegrees / 2.0;
        List<String> locations = new ArrayList<>();
        List<double[]> coords = new ArrayList<>();
        for (int row = 0; row < gridN; row++) {
            for (int col = 0; col < gridN; col++) {
                // Grid interior only (skip the exact edges) to give minima neighbours
                double lat = centerLatitude - half
                        + spanDegrees * (row + 0.5) / gridN;
                double lng = centerLongitude - half
                        + spanDegrees * (col + 0.5) / gridN;
                coords.add(new double[]{lat, lng});
                locations.add(String.format(Locale.US, "%.6f,%.6f", lat, lng));
            }
        }

        List<ElevationPoint> points = fetchElevations(locations);
        return extractLowSpots(points, gridN, maxSuggestions);
    }

    /** Parses the low spots from sampled grid points: pure function, unit-testable. */
    static List<LowSpot> extractLowSpots(List<ElevationPoint> points, int gridN,
                                         int maxSuggestions) {
        if (points.size() < 4 || gridN < 3) {
            return new ArrayList<>();
        }
        // Campus median elevation
        List<Double> elevations = new ArrayList<>();
        for (ElevationPoint point : points) {
            elevations.add(point.elevationMeters);
        }
        Collections.sort(elevations);
        double median = elevations.get(elevations.size() / 2);

        // Local minima: strictly lower than all 8 grid neighbours
        List<LowSpot> spots = new ArrayList<>();
        for (int row = 1; row < gridN - 1; row++) {
            for (int col = 1; col < gridN - 1; col++) {
                int index = row * gridN + col;
                ElevationPoint point = points.get(index);
                boolean isMinimum = true;
                for (int dRow = -1; dRow <= 1 && isMinimum; dRow++) {
                    for (int dCol = -1; dCol <= 1; dCol++) {
                        if (dRow == 0 && dCol == 0) {
                            continue;
                        }
                        ElevationPoint neighbour = points.get(
                                (row + dRow) * gridN + (col + dCol));
                        if (neighbour.elevationMeters <= point.elevationMeters) {
                            isMinimum = false;
                            break;
                        }
                    }
                }
                if (isMinimum) {
                    spots.add(new LowSpot(point.latitude, point.longitude,
                            point.elevationMeters, median - point.elevationMeters));
                }
            }
        }

        // Also include very deep cells (>= 4 m below median) that may not be strict minima
        for (int row = 1; row < gridN - 1; row++) {
            for (int col = 1; col < gridN - 1; col++) {
                ElevationPoint point = points.get(row * gridN + col);
                double depth = median - point.elevationMeters;
                if (depth >= 4.0 && !contains(spots, point)) {
                    spots.add(new LowSpot(point.latitude, point.longitude,
                            point.elevationMeters, depth));
                }
            }
        }

        // Deepest (most flood-prone) first, drop near-duplicates 200 m apart
        spots.sort(Comparator.comparingDouble(
                (LowSpot spot) -> spot.depthBelowMedian).reversed());
        List<LowSpot> deduped = new ArrayList<>();
        for (LowSpot spot : spots) {
            boolean duplicate = false;
            for (LowSpot kept : deduped) {
                if (FloodRiskCalculator.distanceMeters(spot.latitude, spot.longitude,
                        kept.latitude, kept.longitude) < 200.0) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                deduped.add(spot);
            }
        }
        return deduped.size() > maxSuggestions
                ? new ArrayList<>(deduped.subList(0, maxSuggestions)) : deduped;
    }

    private static boolean contains(List<LowSpot> spots, ElevationPoint point) {
        for (LowSpot spot : spots) {
            if (spot.latitude == point.latitude && spot.longitude == point.longitude) {
                return true;
            }
        }
        return false;
    }

    // ---------- OpenTopodata API ----------

    private List<ElevationPoint> fetchElevations(List<String> locations) throws IOException {
        // 100 locations max per request; the demo grid is 9x9 = 81, one call
        String body = String.join("|", locations);
        String address = "https://api.opentopodata.org/v1/srtm90m?locations="
                + body.replace(",", "%2C").replace("|", "%7C");
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(5_000);
        connection.setReadTimeout(20_000);
        try {
            int responseCode = connection.getResponseCode();
            if (responseCode < 200 || responseCode >= 300) {
                throw new IOException("Terrain service returned HTTP " + responseCode + ".");
            }
            String response = readBody(connection.getInputStream());
            try {
                JSONArray results = new JSONObject(response).getJSONArray("results");
                List<ElevationPoint> points = new ArrayList<>();
                for (int i = 0; i < results.length(); i++) {
                    JSONObject item = results.getJSONObject(i);
                    points.add(new ElevationPoint(
                            item.getJSONObject("location").getDouble("lat"),
                            item.getJSONObject("location").getDouble("lng"),
                            item.getDouble("elevation")));
                }
                if (points.size() != locations.size()) {
                    throw new IOException("Terrain service returned an incomplete grid.");
                }
                return points;
            } catch (JSONException exception) {
                throw new IOException("Terrain response could not be parsed.", exception);
            }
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
