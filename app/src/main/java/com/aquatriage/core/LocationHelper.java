package com.aquatriage.core;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;

import androidx.core.content.ContextCompat;

import com.google.android.gms.location.CurrentLocationRequest;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;

/** Shared one-shot high accuracy location lookup. No background permission is requested. */
public final class LocationHelper {
    public interface Callback {
        void onLocation(Location location);
        void onUnavailable(Exception error);
    }

    private LocationHelper() { }

    @SuppressLint("MissingPermission")
    public static void fetchCurrentLocation(Context context, Callback callback) {
        boolean fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        boolean coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        if (!fine && !coarse) {
            callback.onUnavailable(new SecurityException("Location permission was not granted."));
            return;
        }
        CancellationTokenSource cancellation = new CancellationTokenSource();
        CurrentLocationRequest request = new CurrentLocationRequest.Builder()
                .setPriority(fine ? Priority.PRIORITY_HIGH_ACCURACY : Priority.PRIORITY_BALANCED_POWER_ACCURACY)
                .setDurationMillis(8_000)
                .build();
        LocationServices.getFusedLocationProviderClient(context)
                .getCurrentLocation(request, cancellation.getToken())
                .addOnSuccessListener(location -> {
                    if (location == null) callback.onUnavailable(new IllegalStateException("No current location available."));
                    else callback.onLocation(location);
                })
                .addOnFailureListener(callback::onUnavailable);
    }
}
