package com.aquatriage.module5_flood;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.General_Module.model.User;
import com.aquatriage.R;
import com.aquatriage.core.LocationHelper;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import org.osmdroid.views.MapView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Module 5 entry screen. The student flow is one linear path: "You are here"
 * card (live GPS, nearest zone, rainfall, risk) → 1-tap report buttons →
 * nearby users are warned. Admins see the hybrid engine dashboard instead
 * (weather stats, campus map, zone list). One role variant at a time.
 */
public class FloodDashboardActivity extends AppCompatActivity {

    private FloodStore store;
    private FloodAlertDispatcher alertDispatcher;
    private ExecutorService executor;
    private boolean isAdmin;
    private String greetingName;
    private boolean refreshInProgress;
    private String subscribedCriticalZoneId;

    // "You are here" card
    private TextView hereZoneView;
    private TextView hereDistanceView;
    private TextView hereRainfallView;
    private TextView hereRiskView;

    private TextView greetingView;
    private TextView pendingPointsView;
    private TextView alertBanner;
    private TextView alertBannerDetails;
    private TextView weatherStatValue;
    private TextView zonesStatValue;
    private RecyclerView recentList;
    private android.widget.LinearLayout zoneList;
    private TextView recentEmptyView;
    private TextView zoneEmptyView;
    private MapView mapView;

    /** Nearest zone to the user's last known GPS position. */
    private FloodZone nearestZone;
    private double nearestZoneDistance = Double.MAX_VALUE;
    /** Reverse-geocoded place name of the user's GPS fix; null while resolving. */
    private String herePlaceName;
    private Location lastKnownLocation;

    private final ActivityResultLauncher<String> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    refreshHereCard();
                } else {
                    Toast.makeText(this, R.string.m5_location_permission_denied,
                            Toast.LENGTH_LONG).show();
                    setHereStatus(getString(R.string.m5_geofence_unknown));
                }
            });

    /** Adds a back-arrow toolbar above the content, clear of the status bar. */
    private void addUpButtonToolbar() {
        android.widget.FrameLayout root = findViewById(android.R.id.content);
        MaterialToolbar toolbar = new MaterialToolbar(this);
        toolbar.setTitle(R.string.m5_title_flood_watch);
        toolbar.setTitleTextColor(ContextCompat.getColor(this, R.color.aqua_navy));
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back);
        toolbar.setNavigationIconTint(ContextCompat.getColor(this, R.color.aqua_navy));
        toolbar.setNavigationOnClickListener(v -> finish());
        // Edge-to-edge: let the toolbar's applied insets size it to
        // status bar + action bar height, replacing the deprecated
        // status_bar_height guess (which double-compensated with the old
        // fitsSystemWindows and left a big gap above the greeting).
        android.util.TypedValue typedValue = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.actionBarSize, typedValue, true);
        int actionBarHeight = android.util.TypedValue.complexToDimensionPixelSize(
                typedValue.data, getResources().getDisplayMetrics());
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(toolbar, (v, insets) -> {
            int top = insets.getInsets(
                    androidx.core.view.WindowInsetsCompat.Type.statusBars()).top;
            v.setPadding(0, top, 0, 0);
            v.getLayoutParams().height = top + actionBarHeight;
            v.setLayoutParams(v.getLayoutParams());
            return insets;
        });
        toolbar.setElevation(0f);
        root.addView(toolbar, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT));
        // Push the existing content down by the toolbar's exact laid-out height
        // (an estimate here either overlaps the toolbar or clips the map card)
        final View content = root.getChildAt(0);
        toolbar.post(() -> {
            android.widget.FrameLayout.LayoutParams contentParams =
                    (android.widget.FrameLayout.LayoutParams) content.getLayoutParams();
            contentParams.topMargin = toolbar.getHeight();
            content.setLayoutParams(contentParams);
        });
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Standalone preview entry: without a shell session, default to the student
        // variant so the module can be demoed before login navigation is wired up.
        User user = com.aquatriage.General_Module.CoreApp.auth().getCurrentUser();
        isAdmin = user != null && user.isAdmin();
        greetingName = user != null ? user.getFullName()
                : getString(R.string.m5_greeting_guest);
        FloodCampusMap.configureOsmdroid(this);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.m5_activity_flood_dashboard);
        // Issue 16: up button on Flood Watch. Built in code so the layout file is
        // untouched; padded below the status bar so the arrow is actually tappable
        // (edge-to-edge draws it under the status bar otherwise).
        addUpButtonToolbar();

        store = new FloodStore(this);
        alertDispatcher = new FloodAlertDispatcher(this, store);
        executor = Executors.newSingleThreadExecutor();

        bindViews();
        applyRoleVariant();
        render();
        store.startObservationSync(this::render, error -> {
            if (!isFinishing()) {
                Toast.makeText(this, R.string.m5_observation_sync_failed,
                        Toast.LENGTH_LONG).show();
            }
        });

        // Live GPS for the student "You are here" card
        if (!isAdmin) {
            if (hasLocationPermission()) {
                refreshHereCard();
            } else {
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        FloodCampusMap.onResume(mapView);
        // Re-read the store: background weather refresh may have changed risk levels
        render();
        refreshWeather();
    }

    @Override
    protected void onPause() {
        super.onPause();
        FloodCampusMap.onPause(mapView);
    }

    @Override
    protected void onDestroy() {
        if (store != null) store.stopObservationSync();
        super.onDestroy();
        FloodCampusMap.onDestroy(mapView);
        mapView = null; // late GPS callbacks must not render into a dead map
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    // ---------- Role variant ----------

    private void bindViews() {
        hereZoneView = findViewById(R.id.m5_here_zone);
        hereDistanceView = findViewById(R.id.m5_here_distance);
        hereRainfallView = findViewById(R.id.m5_here_rainfall);
        hereRiskView = findViewById(R.id.m5_here_risk);
        greetingView = findViewById(R.id.m5_greeting);
        pendingPointsView = findViewById(R.id.m5_pending_points);
        alertBanner = findViewById(R.id.m5_alert_banner_title);
        alertBannerDetails = findViewById(R.id.m5_alert_banner_details);
        weatherStatValue = findViewById(R.id.m5_stat_weather_value);
        zonesStatValue = findViewById(R.id.m5_stat_zones_value);
        recentList = findViewById(R.id.m5_recent_observations);
        zoneList = findViewById(R.id.m5_zone_list);
        recentEmptyView = findViewById(R.id.m5_recent_empty);
        zoneEmptyView = findViewById(R.id.m5_zone_empty);
        mapView = findViewById(R.id.m5_campus_map);

        MaterialButton poolingButton = findViewById(R.id.m5_button_water_pooling);
        MaterialButton drainButton = findViewById(R.id.m5_button_drain_overflow);
        if (poolingButton != null) {
            poolingButton.setOnClickListener(v -> submitRapidTag(FloodObservation.TAG_WATER_POOLING));
        }
        if (drainButton != null) {
            drainButton.setOnClickListener(v -> submitRapidTag(FloodObservation.TAG_DRAIN_OVERFLOW));
        }

        View seeAll = findViewById(R.id.m5_see_all_tags);
        if (seeAll != null) {
            seeAll.setOnClickListener(v ->
                    startActivity(new Intent(this, FloodMyTagsActivity.class)));
        }
        findViewById(R.id.m5_alert_banner).setOnClickListener(v -> openCriticalZone());
        ImageButton addButton = findViewById(R.id.m5_add_zone_button);
        addButton.setOnClickListener(v -> showAddZoneDialog());
        findViewById(R.id.m5_suggest_zones_button).setOnClickListener(v -> suggestLowZones());
        // Google-Maps-style recenter: jump to the last fix, or fetch one now
        findViewById(R.id.m5_recenter_button).setOnClickListener(v -> {
            Location last = lastKnownLocation;
            if (last != null) {
                FloodCampusMap.centerOn(mapView, last.getLatitude(), last.getLongitude());
            } else {
                refreshHereCard();
            }
        });
    }

    /** Hides the sections the current role must not see (one variant at a time). */
    private void applyRoleVariant() {
        // The campus flood map is shared: admins below the stats, students under "You are here".
        findViewById(R.id.m5_map_card).setVisibility(View.VISIBLE);
        if (isAdmin) {
            greetingView.setVisibility(View.GONE);
            pendingPointsView.setVisibility(View.GONE);
            findViewById(R.id.m5_here_card).setVisibility(View.GONE);
            findViewById(R.id.m5_report_buttons).setVisibility(View.GONE);
            findViewById(R.id.m5_recent_section).setVisibility(View.VISIBLE);
            findViewById(R.id.m5_admin_header).setVisibility(View.VISIBLE);
            findViewById(R.id.m5_admin_stats).setVisibility(View.VISIBLE);
            findViewById(R.id.m5_admin_zones_section).setVisibility(View.VISIBLE);
            findViewById(R.id.m5_add_zone_button).setVisibility(View.VISIBLE);
            return;
        }
        findViewById(R.id.m5_admin_header).setVisibility(View.GONE);
        findViewById(R.id.m5_admin_stats).setVisibility(View.GONE);
        findViewById(R.id.m5_admin_zones_section).setVisibility(View.GONE);
        findViewById(R.id.m5_add_zone_button).setVisibility(View.GONE);
        findViewById(R.id.m5_report_buttons).setVisibility(View.VISIBLE);
        greetingView.setText(getString(R.string.m5_greeting_format, greetingName));
    }

    // ---------- Rendering ----------

    private void render() {
        if (mapView == null || isFinishing() || isDestroyed()) {
            return; // activity torn down; a late GPS callback arrived
        }
        List<FloodZone> zones = store.getZones();
        List<FloodObservation> observations = store.getObservations();
        Map<String, FloodForecast> forecasts = store.getForecasts();

        renderCriticalBanner(zones, forecasts);
        if (isAdmin) {
            renderAdminViews(zones, observations, forecasts);
        } else {
            renderStudentViews(zones, observations);
        }

        // setUp() rebuilds every overlay, so the location dot must be re-applied.
        if (lastKnownLocation != null) {
            FloodCampusMap.showMyLocation(mapView,
                    lastKnownLocation.getLatitude(), lastKnownLocation.getLongitude(),
                    lastKnownLocation.getAccuracy());
        }
    }

    /** Critical alert banner (icon + text + colour, §14.9). */
    private void renderCriticalBanner(List<FloodZone> zones, Map<String, FloodForecast> forecasts) {
        FloodZone criticalZone = findMostCriticalZone(zones, forecasts);
        View banner = findViewById(R.id.m5_alert_banner);
        if (criticalZone == null) {
            banner.setVisibility(View.GONE);
            return;
        }
        banner.setVisibility(View.VISIBLE);
        subscribeToCriticalZone(criticalZone.id);
        FloodForecast forecast = forecasts.get(criticalZone.id);
        double mm = forecast == null ? 0.0 : forecast.worstRainfallMmPerHour();
        alertBanner.setText(getString(
                R.string.m5_alert_banner_title,
                mm, criticalZone.name));
        alertBannerDetails.setText(criticalZone.notes.isEmpty()
                ? getString(R.string.m5_notification_critical_body)
                : criticalZone.notes);
        banner.setTag(criticalZone.id);
    }

    /** Keeps the user subscribed to the live critical zone for real FCM pushes. */
    private void subscribeToCriticalZone(String zoneId) {
        if (zoneId.equals(subscribedCriticalZoneId)) {
            return;
        }
        if (subscribedCriticalZoneId != null) {
            com.google.firebase.messaging.FirebaseMessaging.getInstance()
                    .unsubscribeFromTopic("zone-" + subscribedCriticalZoneId);
        }
        subscribedCriticalZoneId = zoneId;
        com.google.firebase.messaging.FirebaseMessaging.getInstance()
                .subscribeToTopic("zone-" + zoneId)
                .addOnFailureListener(e -> android.util.Log.w("FloodDashboard",
                        "Topic subscribe failed: " + e.getMessage()));
    }

    private void openCriticalZone() {
        String zoneId = (String) findViewById(R.id.m5_alert_banner).getTag();
        if (zoneId != null) {
            openZoneDetail(zoneId);
        }
    }

    private void renderStudentViews(List<FloodZone> zones, List<FloodObservation> observations) {
        pendingPointsView.setText(
                getString(R.string.m5_pending_points, store.getTotalPointsPending()));
        renderHereCard(observations);
        renderRecentObservations(observations, zones);
        // Shared campus map: same zone pins and observation markers the admin sees.
        FloodCampusMap.setUp(mapView, zones, observations, store.getForecasts(),
                zone -> openZoneDetail(zone.id));

        if (lastKnownLocation != null) {
            FloodNearbyToast.checkAndShowNearbyToasts(this, observations, store, lastKnownLocation, observation -> {
                String uid = com.aquatriage.General_Module.auth.FirebaseSession.currentUid();
                if (store.confirmObservationByNearbyUser(observation.id, uid)) {
                    Toast.makeText(this, R.string.m5_toast_confirmed_success, Toast.LENGTH_LONG).show();
                    render();
                }
            });
        }
    }

    // ---------- "You are here" card ----------

    private void renderHereCard(List<FloodObservation> observations) {
        Map<String, FloodForecast> forecasts = store.getForecasts();
        if (nearestZone == null) {
            hereZoneView.setText(herePlaceName != null
                    ? herePlaceName
                    : getString(R.string.m5_here_zone_checking));
            hereDistanceView.setText(getString(R.string.m5_geofence_unknown));
            hereRainfallView.setText(getString(R.string.m5_stat_weather_waiting));
            applyRiskToView(hereRiskView, null, null);
            return;
        }
        hereZoneView.setText(herePlaceName != null
                ? herePlaceName
                : getString(R.string.m5_here_zone_format, nearestZone.name));
        if (nearestZoneDistance > 100_000.0) {
            hereDistanceView.setText(getString(R.string.m5_geofence_off_campus));
        } else {
            hereDistanceView.setText(getString(
                    R.string.m5_geofence_inside, nearestZoneDistance));
        }
        FloodForecast forecast = forecasts.get(nearestZone.id);
        hereRainfallView.setText(forecast == null
                ? getString(R.string.m5_stat_weather_waiting)
                : boldNumbers(getString(R.string.m5_here_forecast,
                        forecast.worstRainfallMmPerHour(), forecast.worstProbabilityPercent())));
        applyRiskToView(hereRiskView, nearestZone, forecast);
    }

    /** Renders the forecast string's <b> spans so only the numbers draw bold. */
    private android.text.Spanned boldNumbers(String html) {
        return android.text.Html.fromHtml(html, android.text.Html.FROM_HTML_MODE_LEGACY);
    }

    /** §15 risk badge on the here-card: colour + label, never colour alone. */
    private void applyRiskToView(TextView view, FloodZone zone, FloodForecast forecast) {
        int fill;
        int textColor;
        String label;
        if (zone == null) {
            fill = R.color.aqua_neutral_tint;
            textColor = R.color.aqua_charcoal;
            label = getString(R.string.m5_risk_unknown);
        } else {
            FloodRiskCalculator.RiskLevel level = FloodRiskCalculator.zoneRiskLevel(
                    zone, forecast, store.getObservations());
            switch (level) {
                case CRITICAL:
                    fill = R.color.aqua_error;
                    textColor = R.color.white;
                    label = getString(R.string.m5_risk_critical);
                    break;
                case ELEVATED:
                    fill = R.color.aqua_amber_tint;
                    textColor = R.color.aqua_amber_ink;
                    label = getString(R.string.m5_risk_elevated);
                    break;
                default:
                    fill = R.color.aqua_blue_tint;
                    textColor = R.color.aqua_navy;
                    label = getString(R.string.m5_risk_low);
                    break;
            }
        }
        view.setText(label);
        view.setBackgroundResource(R.drawable.m5_bg_risk_badge);
        view.getBackground().setTint(ContextCompat.getColor(this, fill));
        view.setTextColor(ContextCompat.getColor(this, textColor));
    }

    /** One-shot GPS: updates nearest zone, distance, rainfall and risk. */
    private void refreshHereCard() {
        setHereStatus(getString(R.string.m5_location_checking));
        LocationHelper.fetchCurrentLocation(this, new LocationHelper.Callback() {
            @Override
            public void onLocation(Location location) {
                runOnUiThread(() -> {
                    boolean firstFix = lastKnownLocation == null;
                    lastKnownLocation = location;
                    findNearestZone(location.getLatitude(), location.getLongitude());
                    resolveHerePlaceName(location.getLatitude(), location.getLongitude());
                    if (firstFix) {
                        // Show the user where they are immediately
                        FloodCampusMap.centerOn(mapView,
                                location.getLatitude(), location.getLongitude());
                    }
                    render();
                    // Persistent Google-Maps-style dot, applied LAST so it stays on
                    // top of every overlay setUp re-added during render.
                    FloodCampusMap.showMyLocation(mapView,
                            location.getLatitude(), location.getLongitude(),
                            location.getAccuracy());
                });
            }

            @Override
            public void onUnavailable(Exception error) {
                runOnUiThread(() -> setHereStatus(getString(R.string.m5_geofence_unknown)));
            }
        });
    }

    private void findNearestZone(double latitude, double longitude) {
        nearestZone = null;
        nearestZoneDistance = Double.MAX_VALUE;
        for (FloodZone zone : store.getZones()) {
            double distance = FloodRiskCalculator.distanceMeters(
                    latitude, longitude, zone.latitude, zone.longitude);
            if (distance < nearestZoneDistance) {
                nearestZone = zone;
                nearestZoneDistance = distance;
            }
        }
    }

    /** Resolves the GPS fix to a real place name for the here-card heading. */
    private void resolveHerePlaceName(double latitude, double longitude) {
        hereZoneView.setText(getString(R.string.m5_here_zone_checking));
        FloodPlaceName.resolve(this, latitude, longitude, placeName -> {
            herePlaceName = placeName;
            renderHereCard(store.getObservations());
        });
    }

    private void setHereStatus(String text) {
        hereZoneView.setText(getString(R.string.m5_here_zone_checking));
        hereDistanceView.setText(text);
    }

    // ---------- 1-Tap report (FR-8, student) ----------

    private void submitRapidTag(String tag) {
        if (!hasLocationPermission()) {
            Toast.makeText(this, R.string.m5_location_permission_denied, Toast.LENGTH_LONG).show();
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
            return;
        }
        setHereStatus(getString(R.string.m5_location_checking));
        LocationHelper.fetchCurrentLocation(this, new LocationHelper.Callback() {
            @Override
            public void onLocation(Location location) {
                submitTagAt(tag, location.getLatitude(), location.getLongitude());
            }

            @Override
            public void onUnavailable(Exception error) {
                runOnUiThread(() -> {
                    Toast.makeText(FloodDashboardActivity.this,
                            R.string.m5_location_failed, Toast.LENGTH_LONG).show();
                    setHereStatus(getString(R.string.m5_geofence_unknown));
                });
            }
        });
    }

    /** Submits the tag into the nearest zone, gated by the FR-8 100 m geofence. */
    private void submitTagAt(String tag, double latitude, double longitude) {
        runOnUiThread(() -> {
            findNearestZone(latitude, longitude);
            if (nearestZone == null) {
                Toast.makeText(this, R.string.m5_zone_empty, Toast.LENGTH_LONG).show();
                render();
                return;
            }
            // FR-8 geofence: the reporter must physically be near the reported point,
            // so a stale GPS fix (or a mock location) can't farm points from afar
            double toReportPoint = lastKnownLocation == null ? Double.MAX_VALUE
                    : FloodRiskCalculator.distanceMeters(lastKnownLocation.getLatitude(),
                    lastKnownLocation.getLongitude(), latitude, longitude);
            if (toReportPoint > FloodObservation.CONFIRM_RADIUS_METERS) {
                Toast.makeText(this, R.string.m5_tag_too_far, Toast.LENGTH_LONG).show();
                setHereStatus(getString(R.string.m5_geofence_unknown));
                return;
            }
            // "Did you mean this place?" — if a low-lying zone is nearby, offer it
            // (reports there are flagged at higher risk)
            FloodZone lowLying = FloodRiskCalculator.nearestLowLyingZone(
                    store.getZones(), latitude, longitude, 250.0);
            if (lowLying != null && !lowLying.id.equals(nearestZone.id)) {
                double lowLyingDistance = FloodRiskCalculator.distanceMeters(
                        latitude, longitude, lowLying.latitude, lowLying.longitude);
                showLowLyingSuggestDialog(tag, latitude, longitude, lowLying, lowLyingDistance);
                return;
            }
            saveTag(tag, latitude, longitude, nearestZone);
        });
    }

    /** Saves the tag into the chosen zone and runs the warning pipeline. */
    private void saveTag(String tag, double latitude, double longitude, FloodZone zone) {
        double distance = FloodRiskCalculator.distanceMeters(
                latitude, longitude, zone.latitude, zone.longitude);
        User currentUser = com.aquatriage.General_Module.CoreApp.auth() == null
                ? null : com.aquatriage.General_Module.CoreApp.auth().getCurrentUser();
        String reporterName = currentUser != null ? currentUser.getFullName() : greetingName;
        FloodObservation observation = FloodObservation.createPending(
                zone, tag, latitude, longitude, System.currentTimeMillis(), distance,
                deviceId(), reporterName);
        List<FloodObservation> updated = FloodObservation.confirmNearby(
                withObservation(observation));
        store.saveObservations(updated);
        // Warn nearby users: dispatch a critical alert if this report pushes
        // the zone over the threshold (FR-7 / NFR-3)
        alertDispatcher.dispatchCriticalAlerts(store.getZones(), store.getForecasts());
        render();
        FloodObservation saved = findObservation(updated, observation.id);
        // Toast waits for the reverse geocode so it always names the exact spot
        FloodPlaceName.resolve(this, latitude, longitude, placeName -> {
            String message = saved != null && saved.isConfirmed()
                    ? getString(R.string.m5_tag_saved_confirmed, placeName,
                            FloodObservation.POINTS_PER_TAG)
                    : getString(R.string.m5_tag_saved_pending, placeName);
            if (zone.lowLying) {
                message += " " + getString(R.string.m5_low_lying_reported, zone.name);
            }
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        });
    }

    /** Finds the updated copy of an observation by id in a list. */
    private static FloodObservation findObservation(List<FloodObservation> observations,
                                                    String id) {
        for (FloodObservation observation : observations) {
            if (observation.id.equals(id)) {
                return observation;
            }
        }
        return null;
    }

    /** Asks whether the flooding is at the low-lying spot instead of the nearest zone. */
    private void showLowLyingSuggestDialog(String tag, double latitude, double longitude,
                                           FloodZone lowLying, double lowLyingDistance) {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.m5_suggest_dialog_title)
                .setMessage(getString(R.string.m5_suggest_dialog_message,
                        lowLying.name, lowLyingDistance, nearestZone.name))
                .setPositiveButton(getString(R.string.m5_suggest_dialog_low_lying, lowLying.name),
                        (dialog, which) -> saveTag(tag, latitude, longitude, lowLying))
                .setNegativeButton(getString(R.string.m5_suggest_dialog_nearest, nearestZone.name),
                        (dialog, which) -> saveTag(tag, latitude, longitude, nearestZone))
                .setNeutralButton(android.R.string.cancel, null)
                .show();
    }

    private List<FloodObservation> withObservation(FloodObservation observation) {
        List<FloodObservation> observations = store.getObservations();
        observations.add(observation);
        return observations;
    }

    private void renderRecentObservations(List<FloodObservation> observations,
                                          List<FloodZone> zones) {
        List<FloodObservation> recent = new ArrayList<>();
        for (int i = observations.size() - 1; i >= 0 && recent.size() < 3; i--) {
            recent.add(observations.get(i));
        }
        recentEmptyView.setVisibility(recent.isEmpty() ? View.VISIBLE : View.GONE);
        if (recentList.getAdapter() == null) {
            recentList.setLayoutManager(new LinearLayoutManager(this));
            recentList.setAdapter(new FloodObservationsAdapter(true, observation ->
                    openZoneDetail(observation.zoneId)));
        }
        ((FloodObservationsAdapter) recentList.getAdapter()).submit(recent, zones);
    }

    private void renderAdminViews(List<FloodZone> zones, List<FloodObservation> observations,
                                  Map<String, FloodForecast> forecasts) {
        double averageRainfall = 0.0;
        if (!forecasts.isEmpty()) {
            for (FloodForecast forecast : forecasts.values()) {
                averageRainfall += forecast.worstRainfallMmPerHour();
            }
            averageRainfall /= forecasts.size();
        }
        weatherStatValue.setText(forecasts.isEmpty()
                ? getString(R.string.m5_stat_weather_waiting)
                : getString(R.string.m5_stat_weather_value, averageRainfall));
        zonesStatValue.setText(getString(R.string.m5_stat_zones_value, zones.size()));

        FloodCampusMap.setUp(mapView, zones, observations, forecasts,
                zone -> openZoneDetail(zone.id));

        zoneEmptyView.setVisibility(zones.isEmpty() ? View.VISIBLE : View.GONE);
        // A static LinearLayout, not a RecyclerView: nested inside the ScrollView a
        // RecyclerView only measures/lays out its first item, hiding every other zone.
        FloodZonesAdapter binder = new FloodZonesAdapter(zone -> openZoneDetail(zone.id));
        binder.submit(zones, observations, forecasts);
        android.widget.LinearLayout zoneListLayout = (android.widget.LinearLayout) zoneList;
        zoneListLayout.removeAllViews();
        android.view.LayoutInflater inflater = getLayoutInflater();
        for (FloodZone zone : zones) {
            View card = inflater.inflate(R.layout.m5_item_flood_zone, zoneListLayout, false);
            binder.bindZone(card, zone);
            zoneListLayout.addView(card);
        }
    }

    private FloodZone findMostCriticalZone(List<FloodZone> zones,
                                           Map<String, FloodForecast> forecasts) {
        FloodZone best = null;
        double bestScore = FloodRiskCalculator.CRITICAL_THRESHOLD - 1.0;
        for (FloodZone zone : zones) {
            FloodForecast forecast = forecasts.get(zone.id);
            if (forecast == null) {
                continue;
            }
            double score = FloodRiskCalculator.warningScore(
                    zone, forecast, store.getObservations());
            if (score >= FloodRiskCalculator.CRITICAL_THRESHOLD && score > bestScore) {
                best = zone;
                bestScore = score;
            }
        }
        return best;
    }

    private void openZoneDetail(String zoneId) {
        Intent intent = new Intent(this, FloodZoneDetailActivity.class);
        intent.putExtra(FloodZoneDetailActivity.EXTRA_ZONE_ID, zoneId);
        startActivity(intent);
    }

    // ---------- Weather refresh (FR-7) ----------

    private void refreshWeather() {
        if (refreshInProgress || executor == null || executor.isShutdown()) {
            return;
        }
        refreshInProgress = true;
        executor.execute(() -> {
            try {
                List<FloodZone> zones = store.getZones();
                if (zones.isEmpty()) {
                    return;
                }
                Map<String, Double> rainfall = new HashMap<>();
                Map<String, FloodForecast> forecasts = new HashMap<>();
                Map<String, String> errors = new HashMap<>();
                OpenMeteoClient client = new OpenMeteoClient();
                for (FloodZone zone : zones) {
                    try {
                        OpenMeteoClient.WeatherReading reading =
                                client.fetchWeather(zone.latitude, zone.longitude, 3);
                        rainfall.put(zone.id, reading.currentPrecipitationMmPerHour);
                        forecasts.put(zone.id, reading.forecast);
                    } catch (IOException | RuntimeException exception) {
                        errors.put(zone.id, exception.getMessage());
                    }
                }
                store.saveWeatherResults(rainfall, errors);
                store.saveForecasts(forecasts);
                // Local warning pipeline first (NFR-3), then server sync for
                // cross-user FCM dispatch when the server is deployed
                alertDispatcher.dispatchCriticalAlerts(zones, forecasts);
                new FloodServerSync().syncZoneRisk(zones, forecasts,
                        store.getObservations(), deviceId());
                runOnUiThread(this::render);
            } catch (IllegalStateException ignored) {
                // storage failure — next resume retries
            } finally {
                refreshInProgress = false;
            }
        });
    }

    // ---------- Terrain-suggested zones (admin) ----------

    /**
     * Finds low-lying spots from SRTM elevation data so nobody has to walk the
     * campus looking for them. Runs on the background executor; offers the deepest
     * spots as a multi-select dialog.
     */
    private void suggestLowZones() {
        Toast.makeText(this, R.string.m5_suggest_scanning, Toast.LENGTH_SHORT).show();
        executor.execute(() -> {
            try {
                List<FloodTerrainExplorer.LowSpot> spots = new FloodTerrainExplorer()
                        .findLowSpots(FloodCampusMap.CAMPUS_LAT, FloodCampusMap.CAMPUS_LNG,
                                0.012, 9, 5);
                runOnUiThread(() -> showLowSpotDialog(spots));
            } catch (IOException exception) {
                runOnUiThread(() -> Toast.makeText(this,
                        getString(R.string.m5_suggest_failed,
                                exception.getMessage() == null ? "" : exception.getMessage()),
                        Toast.LENGTH_LONG).show());
            }
        });
    }

    private void showLowSpotDialog(List<FloodTerrainExplorer.LowSpot> spots) {
        if (spots.isEmpty()) {
            Toast.makeText(this, R.string.m5_suggest_none, Toast.LENGTH_LONG).show();
            return;
        }
        String[] labels = new String[spots.size()];
        final boolean[] checked = new boolean[spots.size()];
        for (int i = 0; i < spots.size(); i++) {
            FloodTerrainExplorer.LowSpot spot = spots.get(i);
            labels[i] = getString(R.string.m5_suggest_item,
                    i + 1, spot.elevationMeters, spot.depthBelowMedian);
        }
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.m5_suggest_title)
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) ->
                        checked[which] = isChecked)
                .setNegativeButton(R.string.m5_add_zone_dialog_cancel, null)
                .setPositiveButton(R.string.m5_suggest_add, (dialog, which) -> {
                    int added = 0;
                    for (int i = 0; i < spots.size(); i++) {
                        if (!checked[i]) {
                            continue;
                        }
                        FloodTerrainExplorer.LowSpot spot = spots.get(i);
                        store.addZone(FloodZone.createLowLying(
                                getString(R.string.m5_suggest_zone_name, i + 1),
                                spot.latitude, spot.longitude, 300,
                                getString(R.string.m5_suggest_zone_notes),
                                spot.depthBelowMedian));
                        added++;
                    }
                    if (added > 0) {
                        render();
                        refreshWeather();
                        Toast.makeText(this,
                                getString(R.string.m5_suggest_added, added),
                                Toast.LENGTH_LONG).show();
                    }
                })
                .show();
    }

    // ---------- Add zone (admin) ----------

    private void showAddZoneDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.m5_dialog_flood_zone, null);
        TextInputEditText nameInput = dialogView.findViewById(R.id.flood_zone_name_input);
        TextInputEditText radiusInput = dialogView.findViewById(R.id.flood_zone_radius_input);
        TextInputEditText notesInput = dialogView.findViewById(R.id.flood_zone_notes_input);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.m5_add_zone_dialog_title)
                .setView(dialogView)
                .setNegativeButton(R.string.m5_add_zone_dialog_cancel, null)
                .setPositiveButton(R.string.m5_add_zone_dialog_save, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    try {
                        String name = readText(nameInput);
                        // Zone location = campus map centre (drag the map first); no typed coordinates
                        org.osmdroid.util.GeoPoint centre =
                                (org.osmdroid.util.GeoPoint) mapView.getMapCenter();
                        int radius = Integer.parseInt(readText(radiusInput));
                        String notes = readText(notesInput);
                        if (name.isEmpty()) {
                            throw new IllegalArgumentException(
                                    getString(R.string.m5_zone_error_name));
                        }
                        store.addZone(FloodZone.create(
                                name, centre.getLatitude(), centre.getLongitude(), radius, notes));
                        dialog.dismiss();
                        render();
                        refreshWeather();
                    } catch (IllegalArgumentException |
                             NullPointerException exception) {
                        Toast.makeText(this,
                                exception.getMessage() == null
                                        ? getString(R.string.m5_zone_error_invalid)
                                        : exception.getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                }));
        dialog.show();
    }

    /** Firebase UID of the signed-in user, so tags and points belong to that account. */
    private String deviceId() {
        String uid = com.aquatriage.General_Module.auth.FirebaseSession.currentUid();
        return uid != null ? uid : "guest";
    }

    private String readText(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    // ---------- Permissions ----------

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }
}
