package com.aquatriage.module5_flood;

import android.Manifest;
import android.content.pm.PackageManager;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.location.Location;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.General_Module.model.User;
import com.aquatriage.R;
import com.aquatriage.core.LocationHelper;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.osmdroid.views.MapView;

import java.util.List;
import java.util.Map;

/**
 * Flood zone detail (NAVIGATION.md §5.2): risk badge, safety advice, zone map,
 * in-map rapid reporting (enabled within 100 m), and admin-only zone controls.
 */
public class FloodZoneDetailActivity extends AppCompatActivity {

    static final String EXTRA_ZONE_ID = "com.aquatriage.module5_flood.ZONE_ID";

    private FloodStore store;
    private boolean isAdmin;
    private String zoneId;

    private TextView zoneNameView;
    private TextView riskBadge;
    private TextView rainfallView;
    private TextView adviceView;
    private TextView reportDistanceView;
    private MaterialButton confirmReportButton;
    private TextView reportHelperView;
    private MapView mapView;
    private RecyclerView nearbyList;

    private double lastKnownLatitude = Double.NaN;
    private double lastKnownLongitude = Double.NaN;
    private MaterialButton useGpsButton;
    private com.google.android.material.button.MaterialButtonToggleGroup tagGroup;
    /** Report point: defaults to the zone centre, follows the map centre when dragged. */
    private double reportLatitude = Double.NaN;
    private double reportLongitude = Double.NaN;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Standalone preview entry: default to the student variant without a session
        User user = com.aquatriage.General_Module.CoreApp.auth().getCurrentUser();
        isAdmin = user != null && user.isAdmin();
        zoneId = getIntent().getStringExtra(EXTRA_ZONE_ID);

        FloodCampusMap.configureOsmdroid(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.m5_activity_zone_detail);

        store = new FloodStore(this);

        zoneNameView = findViewById(R.id.m5_detail_zone_name);
        riskBadge = findViewById(R.id.m5_detail_risk_badge);
        rainfallView = findViewById(R.id.m5_detail_rainfall);
        adviceView = findViewById(R.id.m5_detail_advice);
        reportDistanceView = findViewById(R.id.m5_detail_report_distance);
        confirmReportButton = findViewById(R.id.m5_detail_confirm_report);
        reportHelperView = findViewById(R.id.m5_detail_report_helper);
        mapView = findViewById(R.id.m5_detail_map);
        nearbyList = findViewById(R.id.m5_detail_nearby_list);

        MaterialToolbar toolbar = findViewById(R.id.m5_detail_toolbar);
        // Plain toolbar (not the support action bar): installing it as the action
        // bar hands the nav icon to the ActionBar up path, which silently swallows
        // clicks when DISPLAY_HOME_AS_UP is off.
        toolbar.setNavigationOnClickListener(v -> finish());
        // Same status-bar treatment as the dashboard's up-button toolbar:
        // edge-to-edge draws the toolbar under the status bar, so size it to
        // status bar + action bar height via insets (the old status_bar_height
        // guess was too small and let the title clip under the clock).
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

        confirmReportButton.setOnClickListener(v -> submitReportHere());
        useGpsButton = findViewById(R.id.m5_detail_use_gps);
        useGpsButton.setOnClickListener(v -> checkLiveDistance());
        tagGroup = findViewById(R.id.m5_detail_tag_group);
        tagGroup.check(R.id.m5_detail_tag_pooling);
        findViewById(R.id.m5_detail_validate_button).setOnClickListener(v -> confirmPendingTags());
        findViewById(R.id.m5_detail_clear_button).setOnClickListener(v -> clearActiveAlert());

        if (isAdmin) {
            findViewById(R.id.m5_detail_admin_control).setVisibility(View.VISIBLE);
            findViewById(R.id.m5_detail_reporting_card).setVisibility(View.GONE);
            findViewById(R.id.m5_detail_admin_note_card).setVisibility(View.VISIBLE);
            com.google.android.material.textfield.TextInputEditText noteInput =
                    findViewById(R.id.m5_detail_admin_note_input);
            noteInput.setText(store.getAdminZoneNote(zoneId));
            findViewById(R.id.m5_detail_admin_note_save).setOnClickListener(v -> {
                store.saveAdminZoneNote(zoneId, noteInput.getText().toString());
                Toast.makeText(this, R.string.m5_detail_admin_note_saved, Toast.LENGTH_SHORT).show();
                render(); // re-render the student-visible advice bullets
            });
        } else {
            findViewById(R.id.m5_detail_admin_control).setVisibility(View.GONE);
            findViewById(R.id.m5_detail_reporting_card).setVisibility(View.VISIBLE);
            findViewById(R.id.m5_detail_admin_note_card).setVisibility(View.GONE);
        }

        if (zoneId == null || store.findZone(zoneId) == null) {
            Toast.makeText(this, R.string.m5_detail_zone_missing, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        // Real FCM: users viewing a zone receive that zone's critical alerts
        com.google.firebase.messaging.FirebaseMessaging.getInstance()
                .subscribeToTopic("zone-" + zoneId)
                .addOnFailureListener(e -> Log.w("FloodZoneDetail",
                        "Topic subscribe failed: " + e.getMessage()));
        render();
        store.startObservationSync(this::render, error -> {
            if (!isFinishing()) {
                Toast.makeText(this, R.string.m5_observation_sync_failed,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        FloodCampusMap.onResume(mapView);
    }

    @Override
    protected void onPause() {
        super.onPause();
        FloodCampusMap.onPause(mapView);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        store.stopObservationSync();
        FloodCampusMap.onDestroy(mapView);
        if (zoneId != null) {
            com.google.firebase.messaging.FirebaseMessaging.getInstance()
                    .unsubscribeFromTopic("zone-" + zoneId);
        }
    }

    private void render() {
        FloodZone zone = store.findZone(zoneId);
        if (zone == null) {
            return;
        }
        List<FloodObservation> observations = store.getObservationsForZone(zoneId);
        Map<String, FloodForecast> forecasts = store.getForecasts();
        FloodForecast forecast = forecasts.get(zoneId);
        double mm = forecast == null ? 0.0 : forecast.worstRainfallMmPerHour();

        zoneNameView.setText(zone.name);
        // Advice is composed from live data: forecast, report counts, nearby
        // amenities (fetched off-thread) + the admin's note if one was left
        FloodAdviceEngine.Inputs inputs = new FloodAdviceEngine.Inputs(
                zone, forecast, countPending(observations), countConfirmed(observations),
                null, store.getAdminZoneNote(zoneId));
        FloodAdviceEngine.composeAsync(this, inputs, advice ->
                adviceView.setText(advice));
        rainfallView.setText(android.text.Html.fromHtml(getString(R.string.m5_detail_rainfall_tags,
                mm, forecast == null ? 0 : forecast.worstProbabilityPercent(), observations.size()),
                android.text.Html.FROM_HTML_MODE_LEGACY));

        FloodRiskCalculator.RiskLevel level = FloodRiskCalculator.zoneRiskLevel(
                zone, forecast, store.getObservations());
        applyRiskBadge(level);

        FloodCampusMap.setUpSingleZone(mapView, zone, observations, forecasts);
        addCenterPinOverlay();
        mapView.addMapListener(new org.osmdroid.events.MapListener() {
            @Override
            public boolean onScroll(org.osmdroid.events.ScrollEvent event) {
                org.osmdroid.util.GeoPoint centre =
                        (org.osmdroid.util.GeoPoint) mapView.getMapCenter();
                reportLatitude = centre.getLatitude();
                reportLongitude = centre.getLongitude();
                updateReportDistance();
                return false;
            }

            @Override
            public boolean onZoom(org.osmdroid.events.ZoomEvent event) {
                return false;
            }
        });
        if (!Double.isFinite(reportLatitude)) {
            reportLatitude = zone.latitude;
            reportLongitude = zone.longitude;
        }
        updateReportDistance();

        nearbyList.setLayoutManager(new LinearLayoutManager(this));
        if (isAdmin) {
            // Admins verify tags from their cards; no withdraw, no +pts display
            nearbyList.setAdapter(new FloodObservationsAdapter(false, null,
                    (FloodObservationsAdapter.VerifyListener) this::verifyObservation));
        } else {
            nearbyList.setAdapter(new FloodObservationsAdapter(false, null,
                    (FloodObservationsAdapter.WithdrawListener) this::confirmWithdrawObservation));
        }
        ((FloodObservationsAdapter) nearbyList.getAdapter())
                .submit(observations, store.getZones());

        findViewById(R.id.m5_detail_zone_map_caption).setVisibility(View.VISIBLE);

        if (!isAdmin && Double.isFinite(lastKnownLatitude) && Double.isFinite(lastKnownLongitude)) {
            Location currentLocation = new Location("gps");
            currentLocation.setLatitude(lastKnownLatitude);
            currentLocation.setLongitude(lastKnownLongitude);
            FloodNearbyToast.checkAndShowNearbyToasts(this, store.getObservations(), store, currentLocation, observation -> {
                String uid = com.aquatriage.General_Module.auth.FirebaseSession.currentUid();
                if (store.confirmObservationByNearbyUser(observation.id, uid)) {
                    Toast.makeText(this, R.string.m5_toast_confirmed_success, Toast.LENGTH_LONG).show();
                    render();
                }
            });
        }
    }

    /** §15 badge: colour + label (+ icon per level), never colour alone. */
    private void applyRiskBadge(FloodRiskCalculator.RiskLevel level) {
        int fill;
        int textColor;
        String label;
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
        riskBadge.setText(label);
        riskBadge.setBackgroundResource(R.drawable.m5_bg_risk_badge);
        riskBadge.getBackground().setTint(ContextCompat.getColor(this, fill));
        riskBadge.setTextColor(ContextCompat.getColor(this, textColor));
    }

    // ---------- In-Map Rapid Reporting (§14.9: disabled state + helper text) ----------

    private void checkLiveDistance() {
        FloodZone zone = store.findZone(zoneId);
        if (zone == null) {
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            updateReportDistance();
            return;
        }
        LocationHelper.fetchCurrentLocation(this, new LocationHelper.Callback() {
            @Override
            public void onLocation(Location location) {
                runOnUiThread(() -> {
                    lastKnownLatitude = location.getLatitude();
                    lastKnownLongitude = location.getLongitude();
                    reportLatitude = lastKnownLatitude;
                    reportLongitude = lastKnownLongitude;
                    mapView.getController().animateTo(
                            new org.osmdroid.util.GeoPoint(lastKnownLatitude, lastKnownLongitude));
                    updateReportDistance();
                });
            }

            @Override
            public void onUnavailable(Exception error) {
                runOnUiThread(() -> Toast.makeText(FloodZoneDetailActivity.this,
                        R.string.m5_location_failed, Toast.LENGTH_LONG).show());
            }
        });
    }

    /** Distance from the current report point (map centre or GPS) to the zone centre. */
    private void updateReportDistance() {
        FloodZone zone = store.findZone(zoneId);
        if (zone == null || !Double.isFinite(reportLatitude)) {
            reportDistanceView.setText(getString(R.string.m5_detail_distance_unknown));
            reportHelperView.setText(getString(R.string.m5_detail_helper_unknown));
            return;
        }
        double distance = FloodRiskCalculator.distanceMeters(
                reportLatitude, reportLongitude, zone.latitude, zone.longitude);
        confirmReportButton.setEnabled(true);
        reportDistanceView.setText(getString(R.string.m5_detail_distance_value, distance));
        reportHelperView.setText(getString(R.string.m5_detail_helper_outside));
    }

    /** Fixed pin drawn at the map centre: drag the map to move the report point. */
    private void addCenterPinOverlay() {
        ViewGroup parent = (ViewGroup) mapView.getParent();
        android.widget.ImageView pin = new android.widget.ImageView(this);
        pin.setImageResource(R.drawable.ic_location);
        pin.setColorFilter(ContextCompat.getColor(this, R.color.aqua_navy));
        pin.setContentDescription(getString(R.string.m5_detail_pin_desc));
        int size = (int) (getResources().getDisplayMetrics().density * 32);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(size, size,
                android.view.Gravity.CENTER_HORIZONTAL | android.view.Gravity.CENTER_VERTICAL);
        params.bottomMargin = size / 2; // pin tip sits exactly on the map centre
        parent.addView(pin, params);
    }

    private void submitReportHere() {
        if (!Double.isFinite(reportLatitude) || !Double.isFinite(reportLongitude)) {
            Toast.makeText(this, R.string.m5_location_failed, Toast.LENGTH_LONG).show();
            return;
        }
        // FR-8 geofence: the reporter's own GPS must be within 100 m of the spot they
        // are tagging, so a dragged pin far from where they stand can't earn points
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, R.string.m5_location_permission_denied, Toast.LENGTH_LONG).show();
            return;
        }
        LocationHelper.fetchCurrentLocation(this, new LocationHelper.Callback() {
            @Override
            public void onLocation(Location location) {
                runOnUiThread(() -> {
                    FloodZone currentZone = store.findZone(zoneId);
                    if (currentZone == null) {
                        return;
                    }
                    lastKnownLatitude = location.getLatitude();
                    lastKnownLongitude = location.getLongitude();
                    // The report point must lie inside THIS zone's circle: a GPS
                    // fix from another area must not file a tag under this zone
                    double toZone = FloodRiskCalculator.distanceMeters(
                            reportLatitude, reportLongitude,
                            currentZone.latitude, currentZone.longitude);
                    if (toZone > currentZone.radiusMeters) {
                        Toast.makeText(FloodZoneDetailActivity.this,
                                getString(R.string.m5_tag_outside_zone, Math.round(toZone),
                                        currentZone.name, currentZone.radiusMeters),
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (FloodRiskCalculator.distanceMeters(lastKnownLatitude,
                            lastKnownLongitude, reportLatitude, reportLongitude)
                            > FloodObservation.CONFIRM_RADIUS_METERS) {
                        Toast.makeText(FloodZoneDetailActivity.this,
                                R.string.m5_tag_too_far, Toast.LENGTH_LONG).show();
                        return;
                    }
                    saveReport();
                });
            }

            @Override
            public void onUnavailable(Exception error) {
                runOnUiThread(() -> Toast.makeText(FloodZoneDetailActivity.this,
                        R.string.m5_location_failed, Toast.LENGTH_LONG).show());
            }
        });
    }

    /** Saves the pending tag at the report point; geofence already validated. */
    private void saveReport() {
        FloodZone zone = store.findZone(zoneId);
        if (zone == null) {
            return;
        }
        double distance = FloodRiskCalculator.distanceMeters(
                reportLatitude, reportLongitude, zone.latitude, zone.longitude);
        boolean drainSelected = tagGroup.getCheckedButtonId() == R.id.m5_detail_tag_drain;
        String tag = drainSelected
                ? FloodObservation.TAG_DRAIN_OVERFLOW : FloodObservation.TAG_WATER_POOLING;
        User currentUser = com.aquatriage.General_Module.CoreApp.auth() == null
                ? null : com.aquatriage.General_Module.CoreApp.auth().getCurrentUser();
        String reporterName = currentUser != null ? currentUser.getFullName() : "Student";
        FloodObservation observation = FloodObservation.createPending(
                zone, tag,
                reportLatitude, reportLongitude, System.currentTimeMillis(), distance,
                deviceId(), reporterName);
        List<FloodObservation> updated = FloodObservation.confirmNearby(
                withObservation(observation));
        store.saveObservations(updated);
        render();
        FloodObservation saved = findObservation(updated, observation.id);
        // Toast waits for the reverse geocode so it always names the spot
        FloodPlaceName.resolve(this, reportLatitude, reportLongitude, placeName -> {
            String message = saved != null && saved.isConfirmed()
                    ? getString(R.string.m5_tag_saved_confirmed, placeName,
                            FloodObservation.POINTS_PER_TAG)
                    : getString(R.string.m5_tag_saved_pending, placeName);
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        });
    }

    /** Finds the updated copy of an observation by id in a list. */
    private static FloodObservation findObservation(List<FloodObservation> observations,
                                                    String id) {
        for (FloodObservation candidate : observations) {
            if (candidate.id.equals(id)) {
                return candidate;
            }
        }
        return null;
    }

    private static int countPending(List<FloodObservation> observations) {
        int count = 0;
        for (FloodObservation observation : observations) {
            if (!observation.isConfirmed()) {
                count++;
            }
        }
        return count;
    }

    private static int countConfirmed(List<FloodObservation> observations) {
        int count = 0;
        for (FloodObservation observation : observations) {
            if (observation.isConfirmed()) {
                count++;
            }
        }
        return count;
    }

    /** Firebase UID of the signed-in user, so tags and points belong to that account. */
    private String deviceId() {
        String uid = com.aquatriage.General_Module.auth.FirebaseSession.currentUid();
        return uid != null ? uid : "guest";
    }

    private List<FloodObservation> withObservation(FloodObservation observation) {
        List<FloodObservation> observations = store.getObservations();
        observations.add(observation);
        return observations;
    }

    // ---------- Admin zone control ----------

    /** Admin verifies one pending tag from the Nearby Crowdsourced Tags list. */
    private void verifyObservation(FloodObservation observation) {
        if (store.confirmObservation(observation.id)) {
            Toast.makeText(this, R.string.m5_verify_done, Toast.LENGTH_SHORT).show();
            render();
        }
    }

    /** Confirms, then hard-deletes the user's own pending tag from this list. */
    private void confirmWithdrawObservation(FloodObservation observation) {
        if (observation.isConfirmed()) {
            return; // confirmed tags earned points and are locked
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.m5_withdraw_title)
                .setMessage(R.string.m5_withdraw_message)
                .setNegativeButton(R.string.m5_withdraw_cancel, null)
                .setPositiveButton(R.string.m5_withdraw_confirm, (dialog, which) -> {
                    if (store.removeObservation(observation.id)) {
                        render();
                        Toast.makeText(this, R.string.m5_withdraw_done,
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void confirmPendingTags() {
        int confirmed = store.confirmObservationsForZone(zoneId);
        render();
        Toast.makeText(this, getString(R.string.m5_detail_validated, confirmed),
                Toast.LENGTH_LONG).show();
    }

    private void clearActiveAlert() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.m5_detail_clear_title)
                .setMessage(getString(R.string.m5_detail_clear_message))
                .setNegativeButton(R.string.m5_detail_clear_cancel, null)
                .setPositiveButton(R.string.m5_detail_clear_confirm, (dialog, which) -> {
                    store.clearAlertsForZone(zoneId);
                    Toast.makeText(this, R.string.m5_detail_clear_done, Toast.LENGTH_SHORT).show();
                })
                .show();
    }
}
