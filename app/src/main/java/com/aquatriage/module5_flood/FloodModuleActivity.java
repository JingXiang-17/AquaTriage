package com.aquatriage.module5_flood;

import android.Manifest;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.aquatriage.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class FloodModuleActivity extends AppCompatActivity {
    private static final int REQUEST_LOCATION = 501;
    private static final int WEATHER_JOB_ID = 502;
    private static final long WEATHER_REFRESH_INTERVAL_MILLIS = 15 * 60 * 1000L;
    private static final double REPORT_GEOFENCE_METERS = 100.0;
    private static final double PROTOTYPE_RAINFALL_WEIGHT = 1.0;
    private static final double PROTOTYPE_REPORT_WEIGHT = 1.0;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Map<String, Double> rainfallByZone = new HashMap<>();
    private final Map<String, String> weatherErrorsByZone = new HashMap<>();
    private FloodStore store;
    private LinearLayout zoneList;
    private TextView zoneEmptyState;
    private TextView weatherSummary;
    private TextView observationsSummary;
    private MaterialButton refreshButton;
    private FloodZone pendingReportZone;
    private String pendingReportTag;
    private LocationListener locationListener;
    private Runnable locationTimeout;
    private boolean refreshInProgress;

    private final Runnable periodicRefresh = new Runnable() {
        @Override
        public void run() {
            refreshWeather();
            handler.postDelayed(this, WEATHER_REFRESH_INTERVAL_MILLIS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        store = new FloodStore(this);
        rainfallByZone.putAll(store.getRainfallByZone());
        weatherErrorsByZone.putAll(store.getWeatherErrorsByZone());

        setContentView(R.layout.m5_activity_flood_module);
        View scrollView = findViewById(R.id.flood_scroll);
        ViewCompat.setOnApplyWindowInsetsListener(scrollView, (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(0, systemBars.top, 0, systemBars.bottom);
            return insets;
        });
        weatherSummary = findViewById(R.id.flood_weather_summary);
        refreshButton = findViewById(R.id.flood_refresh_button);
        refreshButton.setOnClickListener(view -> refreshWeather());
        MaterialButton addZoneButton = findViewById(R.id.flood_add_zone_button);
        addZoneButton.setOnClickListener(view -> showAddZoneDialog());
        zoneList = findViewById(R.id.flood_zone_list);
        zoneEmptyState = findViewById(R.id.flood_zone_empty_state);
        observationsSummary = findViewById(R.id.flood_observations_summary);
        renderZones();
        scheduleBackgroundWeatherRefresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshWeather();
        handler.removeCallbacks(periodicRefresh);
        handler.postDelayed(periodicRefresh, WEATHER_REFRESH_INTERVAL_MILLIS);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(periodicRefresh);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        cancelLocationRequest();
        executor.shutdownNow();
        super.onDestroy();
    }

    private void showAddZoneDialog() {
        View form = LayoutInflater.from(this).inflate(R.layout.m5_dialog_flood_zone, null, false);
        TextInputEditText name = form.findViewById(R.id.flood_zone_name_input);
        TextInputEditText latitude = form.findViewById(R.id.flood_zone_latitude_input);
        TextInputEditText longitude = form.findViewById(R.id.flood_zone_longitude_input);
        TextInputEditText radius = form.findViewById(R.id.flood_zone_radius_input);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.flood_zone_dialog_title)
                .setView(form)
                .setNegativeButton(R.string.flood_zone_dialog_cancel, null)
                .setPositiveButton(R.string.flood_zone_dialog_save, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> {
                    try {
                        FloodZone zone = FloodZone.create(
                                readText(name),
                                Double.parseDouble(readText(latitude)),
                                Double.parseDouble(readText(longitude)),
                                Integer.parseInt(readText(radius)));
                        store.addZone(zone);
                        renderZones();
                        dialog.dismiss();
                    } catch (IllegalArgumentException | NullPointerException exception) {
                        showMessage(exception.getMessage());
                    }
                }));
        dialog.show();
    }

    private void renderZones() {
        if (zoneList == null || zoneEmptyState == null) {
            return;
        }
        zoneList.removeAllViews();
        List<FloodZone> zones = store.getZones();
        List<FloodObservation> observations = store.getObservations();
        observationsSummary.setText(getResources().getQuantityString(
                R.plurals.flood_saved_observations, observations.size(), observations.size()));

        if (zones.isEmpty()) {
            zoneEmptyState.setVisibility(View.VISIBLE);
            return;
        }

        zoneEmptyState.setVisibility(View.GONE);
        for (FloodZone zone : zones) {
            zoneList.addView(createZoneCard(zone, observations));
        }
    }

    private View createZoneCard(FloodZone zone, List<FloodObservation> observations) {
        View zoneCard = LayoutInflater.from(this)
                .inflate(R.layout.m5_item_flood_zone, zoneList, false);
        TextView name = zoneCard.findViewById(R.id.flood_zone_name);
        TextView coordinates = zoneCard.findViewById(R.id.flood_zone_coordinates);
        TextView rainfallView = zoneCard.findViewById(R.id.flood_zone_rainfall);
        TextView nearbyTagsView = zoneCard.findViewById(R.id.flood_zone_nearby_tags);
        TextView scoreView = zoneCard.findViewById(R.id.flood_zone_score);
        name.setText(zone.name);
        coordinates.setText(getString(R.string.flood_zone_coordinates,
                zone.latitude, zone.longitude, zone.radiusMeters));
        Double rainfall = rainfallByZone.get(zone.id);
        String weatherError = weatherErrorsByZone.get(zone.id);
        if (rainfall != null) {
            int nearbyCount = FloodRiskCalculator.countNearbyObservations(zone, observations);
            double score = FloodRiskCalculator.calculateScore(rainfall, nearbyCount,
                    PROTOTYPE_RAINFALL_WEIGHT, PROTOTYPE_REPORT_WEIGHT);
            rainfallView.setText(getString(R.string.flood_rainfall, rainfall));
            nearbyTagsView.setText(getString(R.string.flood_nearby_tags, nearbyCount));
            scoreView.setText(getString(R.string.flood_prototype_score, score));
        } else if (weatherError != null) {
            rainfallView.setText(getString(R.string.flood_weather_unavailable, weatherError));
            rainfallView.setTextColor(ContextCompat.getColor(this, R.color.aqua_error));
            nearbyTagsView.setVisibility(View.GONE);
            scoreView.setVisibility(View.GONE);
        } else {
            rainfallView.setText(R.string.flood_waiting_for_weather);
            nearbyTagsView.setVisibility(View.GONE);
            scoreView.setVisibility(View.GONE);
        }

        MaterialButton waterButton = zoneCard.findViewById(R.id.flood_report_pooling);
        waterButton.setOnClickListener(view -> beginReport(zone, "WATER_POOLING"));
        MaterialButton drainButton = zoneCard.findViewById(R.id.flood_report_drain);
        drainButton.setOnClickListener(view -> beginReport(zone, "DRAIN_OVERFLOW"));
        return zoneCard;
    }

    private void refreshWeather() {
        if (refreshInProgress || isFinishing() || store == null) {
            return;
        }
        List<FloodZone> zones = store.getZones();
        if (zones.isEmpty()) {
            weatherSummary.setText(R.string.flood_weather_needs_zone);
            return;
        }
        refreshInProgress = true;
        refreshButton.setEnabled(false);
        weatherSummary.setText(R.string.flood_weather_loading);
        executor.execute(() -> {
            Map<String, Double> readings = new HashMap<>();
            Map<String, String> errors = new HashMap<>();
            OpenMeteoClient client = new OpenMeteoClient();
            for (FloodZone zone : zones) {
                try {
                    readings.put(zone.id,
                            client.fetchPrecipitationMmPerHour(zone.latitude, zone.longitude));
                } catch (java.io.IOException exception) {
                    errors.put(zone.id, exception.getMessage());
                }
            }
            String persistenceError = null;
            try {
                store.saveWeatherResults(readings, errors);
            } catch (IllegalStateException exception) {
                persistenceError = exception.getMessage();
            }
            String finalPersistenceError = persistenceError;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                rainfallByZone.clear();
                rainfallByZone.putAll(readings);
                weatherErrorsByZone.clear();
                weatherErrorsByZone.putAll(errors);
                refreshInProgress = false;
                refreshButton.setEnabled(true);
                weatherSummary.setText(finalPersistenceError != null
                        ? getString(R.string.flood_weather_save_failed, finalPersistenceError)
                        : errors.isEmpty()
                        ? getString(R.string.flood_weather_updated)
                        : getString(R.string.flood_weather_load_failed, errors.size()));
                renderZones();
            });
        });
    }

    private void scheduleBackgroundWeatherRefresh() {
        JobScheduler scheduler = getSystemService(JobScheduler.class);
        if (scheduler == null) {
            weatherSummary.setText(R.string.flood_background_weather_unavailable);
            return;
        }
        JobInfo job = new JobInfo.Builder(WEATHER_JOB_ID,
                new ComponentName(this, FloodWeatherJobService.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .setPeriodic(WEATHER_REFRESH_INTERVAL_MILLIS)
                .build();
        if (scheduler.schedule(job) != JobScheduler.RESULT_SUCCESS) {
            weatherSummary.setText(R.string.flood_background_weather_schedule_failed);
        }
    }

    private void beginReport(FloodZone zone, String tag) {
        pendingReportZone = zone;
        pendingReportTag = tag;
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            }, REQUEST_LOCATION);
            return;
        }
        acquireLocationAndSubmit();
    }

    private void acquireLocationAndSubmit() {
        if (pendingReportZone == null || pendingReportTag == null) {
            return;
        }
        LocationManager locationManager =
                (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (locationManager == null) {
            showMessage(getString(R.string.flood_location_service_unavailable));
            return;
        }

        if (locationListener != null) {
            cancelLocationRequest();
        }
        showMessage(getString(R.string.flood_location_checking));
        locationListener = new LocationListener() {
            @Override
            public void onLocationChanged(@NonNull Location location) {
                cancelLocationRequest();
                submitObservation(location);
            }

            @Override
            public void onProviderEnabled(@NonNull String provider) {
            }

            @Override
            public void onProviderDisabled(@NonNull String provider) {
            }

            @Override
            public void onStatusChanged(String provider, int status, Bundle extras) {
            }
        };
        boolean requested = false;
        try {
            for (String provider : locationManager.getProviders(true)) {
                if (LocationManager.GPS_PROVIDER.equals(provider)
                        || LocationManager.NETWORK_PROVIDER.equals(provider)
                        || LocationManager.PASSIVE_PROVIDER.equals(provider)) {
                    locationManager.requestSingleUpdate(provider, locationListener,
                            Looper.getMainLooper());
                    requested = true;
                }
            }
        } catch (SecurityException exception) {
            cancelLocationRequest();
            showMessage(getString(R.string.flood_location_permission_required));
            return;
        }
        if (!requested) {
            cancelLocationRequest();
            showMessage(getString(R.string.flood_location_enable));
            return;
        }
        locationTimeout = () -> {
            cancelLocationRequest();
            showMessage(getString(R.string.flood_location_timeout));
        };
        handler.postDelayed(locationTimeout, 20_000);
    }

    private void submitObservation(Location location) {
        FloodZone zone = pendingReportZone;
        String tag = pendingReportTag;
        pendingReportZone = null;
        pendingReportTag = null;
        if (zone == null || tag == null) {
            return;
        }
        double distance = FloodRiskCalculator.distanceMeters(location.getLatitude(),
                location.getLongitude(), zone.latitude, zone.longitude);
        if (distance > REPORT_GEOFENCE_METERS) {
            showMessage(getString(R.string.flood_location_too_far, distance));
            return;
        }
        FloodObservation observation = FloodObservation.create(zone, tag,
                location.getLatitude(), location.getLongitude(), System.currentTimeMillis());
        try {
            store.addObservation(observation);
            renderZones();
            showMessage(getString(tag.equals("WATER_POOLING")
                    ? R.string.flood_water_saved : R.string.flood_drain_saved));
        } catch (IllegalStateException exception) {
            showMessage(exception.getMessage());
        }
    }

    private void cancelLocationRequest() {
        if (locationListener != null) {
            LocationManager locationManager =
                    (LocationManager) getSystemService(Context.LOCATION_SERVICE);
            if (locationManager != null) {
                try {
                    locationManager.removeUpdates(locationListener);
                } catch (SecurityException ignored) {
                    // The permission may have been revoked while the request was active.
                }
            }
            locationListener = null;
        }
        if (locationTimeout != null) {
            handler.removeCallbacks(locationTimeout);
            locationTimeout = null;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_LOCATION) {
            return;
        }
        boolean granted = false;
        for (int result : grantResults) {
            granted |= result == PackageManager.PERMISSION_GRANTED;
        }
        if (granted) {
            acquireLocationAndSubmit();
        } else {
            pendingReportZone = null;
            pendingReportTag = null;
            showMessage(getString(R.string.flood_location_denied));
        }
    }

    private void showMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private static String readText(TextInputEditText field) {
        return field == null || field.getText() == null ? "" : field.getText().toString().trim();
    }
}
