package com.aquatriage.module5_flood;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

final class OpenMeteoClient {
    double fetchPrecipitationMmPerHour(double latitude, double longitude) throws IOException {
        String address = String.format(Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.6f&longitude=%.6f"
                        + "&current=precipitation&timezone=auto",
                latitude, longitude);
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(5_000);
        connection.setReadTimeout(8_000);

        try {
            int responseCode = connection.getResponseCode();
            if (responseCode < 200 || responseCode >= 300) {
                throw new IOException("Weather service returned HTTP " + responseCode + ".");
            }
            String body = readBody(connection.getInputStream());
            try {
                JSONObject current = new JSONObject(body).getJSONObject("current");
                double precipitation = current.getDouble("precipitation");
                if (!Double.isFinite(precipitation) || precipitation < 0.0) {
                    throw new IOException("Weather service returned an invalid precipitation value.");
                }
                return precipitation;
            } catch (JSONException exception) {
                throw new IOException("Weather response did not contain current precipitation.", exception);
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
