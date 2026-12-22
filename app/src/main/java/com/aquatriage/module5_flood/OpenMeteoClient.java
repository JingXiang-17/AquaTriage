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
import java.util.Locale;

final class OpenMeteoClient {
    /**
     * Current rainfall plus the next {@code forecastHours} hours of forecast
     * (precipitation rate and probability) for one location.
     */
    static final class WeatherReading {
        final double currentPrecipitationMmPerHour;
        final FloodForecast forecast;

        WeatherReading(double currentPrecipitationMmPerHour, FloodForecast forecast) {
            this.currentPrecipitationMmPerHour = currentPrecipitationMmPerHour;
            this.forecast = forecast;
        }
    }

    WeatherReading fetchWeather(double latitude, double longitude, int forecastHours)
            throws IOException {
        String address = String.format(Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.6f&longitude=%.6f"
                        + "&current=precipitation"
                        + "&hourly=precipitation,precipitation_probability"
                        + "&forecast_hours=%d&timezone=auto",
                latitude, longitude, forecastHours);
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(5_000);
        connection.setReadTimeout(10_000);

        try {
            int responseCode = connection.getResponseCode();
            if (responseCode < 200 || responseCode >= 300) {
                throw new IOException("Weather service returned HTTP " + responseCode + ".");
            }
            String body = readBody(connection.getInputStream());
            try {
                JSONObject root = new JSONObject(body);
                double current = root.getJSONObject("current").getDouble("precipitation");
                if (!Double.isFinite(current) || current < 0.0) {
                    throw new IOException("Weather service returned an invalid precipitation value.");
                }
                JSONObject hourly = root.getJSONObject("hourly");
                JSONArray precipitation = hourly.getJSONArray("precipitation");
                JSONArray probability = hourly.getJSONArray("precipitation_probability");
                int hours = Math.min(precipitation.length(), probability.length());
                double[] mm = new double[hours];
                int[] percent = new int[hours];
                for (int i = 0; i < hours; i++) {
                    mm[i] = precipitation.optDouble(i, 0.0);
                    percent[i] = probability.optInt(i, 0);
                }
                if (hours == 0) {
                    throw new IOException("Weather service returned no forecast hours.");
                }
                return new WeatherReading(current, new FloodForecast(mm, percent));
            } catch (JSONException exception) {
                throw new IOException("Weather response could not be parsed.", exception);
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
