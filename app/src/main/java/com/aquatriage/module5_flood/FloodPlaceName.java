package com.aquatriage.module5_flood;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.os.Handler;
import android.os.Looper;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Resolves a human-readable place name for a coordinate via the platform
 * Geocoder (Google's backend on Play devices, OSM/Nominatim elsewhere).
 * Network I/O, so never call {@link #resolveSync} on the main thread.
 */
public final class FloodPlaceName {

    public interface Callback {
        void onResolved(String name);
    }

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private FloodPlaceName() {
    }

    /** Resolves off the main thread and posts the name back on the main thread. */
    public static void resolve(Context context, double latitude, double longitude,
                               Callback callback) {
        EXECUTOR.execute(() -> {
            String name = resolveSync(context.getApplicationContext(),
                    latitude, longitude);
            MAIN.post(() -> callback.onResolved(name));
        });
    }

    /** Best-effort reverse geocode; falls back to "lat, lon" when offline. */
    public static String resolveSync(Context context, double latitude, double longitude) {
        try {
            Geocoder geocoder = new Geocoder(context, Locale.getDefault());
            if (geocoder.isPresent()) {
                List<Address> addresses = geocoder.getFromLocation(latitude, longitude, 1);
                if (addresses != null && !addresses.isEmpty()) {
                    Address address = addresses.get(0);
                    if (address.getMaxAddressLineIndex() >= 0) {
                        String line = address.getAddressLine(0);
                        if (line != null && !line.trim().isEmpty()) {
                            return line.trim();
                        }
                    }
                    String feature = safe(address.getFeatureName());
                    String locality = safe(address.getSubLocality());
                    if (locality.isEmpty()) {
                        locality = safe(address.getLocality());
                    }
                    String combined = feature.isEmpty() ? locality
                            : (locality.isEmpty() ? feature : feature + ", " + locality);
                    if (!combined.isEmpty()) {
                        return combined;
                    }
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // Offline, throttled, or out of range — fall through to coordinates
        }
        return String.format(Locale.US, "%.5f, %.5f", latitude, longitude);
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
