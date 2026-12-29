package com.aquatriage.module5_flood;

import android.content.Intent;
import android.location.Location;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aquatriage.R;
import com.aquatriage.core.LocationHelper;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Flood Reports & Alerts (student/admin): Displays all crowdsourced flood reports
 * by all users ordered primarily by distance (closest first), then by time (latest first).
 */
public class FloodMyTagsActivity extends AppCompatActivity {

    private FloodStore store;
    private FloodObservationFilter filter = FloodObservationFilter.ALL;
    private Location userLocation;

    private TextView creditedView;
    private TextView pendingView;
    private RecyclerView tagsList;
    private TextView tagsEmptyView;
    private RecyclerView alertsList;
    private TextView alertsEmptyView;
    private Chip allChip;
    private Chip pendingChip;
    private Chip creditedChip;

    enum FloodObservationFilter { ALL, MY_TAGS, PENDING, CREDITED }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.m5_activity_my_tags);

        store = new FloodStore(this);

        creditedView = findViewById(R.id.m5_tags_credited_value);
        pendingView = findViewById(R.id.m5_tags_pending_value);
        tagsList = findViewById(R.id.m5_tags_list);
        tagsEmptyView = findViewById(R.id.m5_tags_empty);
        alertsList = findViewById(R.id.m5_alerts_list);
        alertsEmptyView = findViewById(R.id.m5_alerts_empty);
        allChip = findViewById(R.id.m5_filter_all);
        pendingChip = findViewById(R.id.m5_filter_pending);
        creditedChip = findViewById(R.id.m5_filter_credited);

        MaterialToolbar toolbar = findViewById(R.id.m5_tags_toolbar);
        toolbar.setTitle("All Flood Reports");
        // Plain toolbar (not the support action bar): the action-bar up path
        // silently swallows nav-icon clicks when DISPLAY_HOME_AS_UP is off.
        toolbar.setNavigationOnClickListener(v -> finish());
        // Edge-to-edge: keep the toolbar below the status bar so the arrow is tappable.
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(toolbar, (v, insets) -> {
            int top = insets.getInsets(
                    androidx.core.view.WindowInsetsCompat.Type.statusBars()).top;
            v.setPadding(0, top, 0, 0);
            return insets;
        });

        TextView listTitle = findViewById(R.id.m5_tags_list_title);
        if (listTitle != null) {
            listTitle.setText("All Flood Reports (Distance & Time)");
        }

        allChip.setOnClickListener(v -> applyFilter(FloodObservationFilter.ALL));
        pendingChip.setOnClickListener(v -> applyFilter(FloodObservationFilter.PENDING));
        creditedChip.setOnClickListener(v -> applyFilter(FloodObservationFilter.CREDITED));

        fetchLocation();
        render();
        store.startObservationSync(this::render, error -> {
            if (!isFinishing()) {
                android.widget.Toast.makeText(this,
                        R.string.m5_observation_sync_failed,
                        android.widget.Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        fetchLocation();
        render();
    }

    @Override
    protected void onDestroy() {
        if (store != null) store.stopObservationSync();
        super.onDestroy();
    }

    private void fetchLocation() {
        LocationHelper.fetchCurrentLocation(this, new LocationHelper.Callback() {
            @Override
            public void onLocation(Location location) {
                runOnUiThread(() -> {
                    userLocation = location;
                    renderTags();
                });
            }

            @Override
            public void onUnavailable(Exception error) {
            }
        });
    }

    private void applyFilter(FloodObservationFilter newFilter) {
        filter = newFilter;
        allChip.setChecked(filter == FloodObservationFilter.ALL);
        pendingChip.setChecked(filter == FloodObservationFilter.PENDING);
        creditedChip.setChecked(filter == FloodObservationFilter.CREDITED);
        renderTags();
    }

    private void render() {
        int credited = store.getTotalPointsCredited();
        int pending = store.getTotalPointsPending();
        creditedView.setText(getString(R.string.m5_tags_credited, credited));
        pendingView.setText(getString(R.string.m5_tags_pending, pending));
        renderTags();
        renderAlerts();
    }

    private void renderTags() {
        List<FloodObservation> observations = store.getObservations();
        List<FloodObservation> filtered = new ArrayList<>();
        String uid = com.aquatriage.General_Module.auth.FirebaseSession.currentUid();

        for (FloodObservation observation : observations) {
            boolean include = false;
            switch (filter) {
                case ALL:
                    include = true; // Show EVERY report by ALL users
                    break;
                case MY_TAGS:
                    include = uid != null && uid.equals(observation.reporterId);
                    break;
                case PENDING:
                    include = !observation.isConfirmed();
                    break;
                case CREDITED:
                    include = observation.isConfirmed();
                    break;
            }
            if (include) {
                filtered.add(observation);
            }
        }

        // Sort: DISTANCE first (closest at top), then TIME (latest first)
        Collections.sort(filtered, (a, b) -> {
            if (userLocation != null) {
                double distA = FloodRiskCalculator.distanceMeters(
                        userLocation.getLatitude(), userLocation.getLongitude(),
                        a.latitude, a.longitude);
                double distB = FloodRiskCalculator.distanceMeters(
                        userLocation.getLatitude(), userLocation.getLongitude(),
                        b.latitude, b.longitude);
                int distComp = Double.compare(distA, distB);
                if (distComp != 0) {
                    return distComp;
                }
            }
            return Long.compare(b.createdAt, a.createdAt);
        });

        tagsEmptyView.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        if (tagsList.getAdapter() == null) {
            tagsList.setLayoutManager(new LinearLayoutManager(this));
            FloodObservationsAdapter.Listener openDetail = observation -> {
                Intent intent = new Intent(this, FloodZoneDetailActivity.class);
                intent.putExtra(FloodZoneDetailActivity.EXTRA_ZONE_ID, observation.zoneId);
                startActivity(intent);
            };
            tagsList.setAdapter(new FloodObservationsAdapter(true, openDetail,
                    this::confirmWithdraw,
                    this::confirmReport));
        }
        ((FloodObservationsAdapter) tagsList.getAdapter())
                .submit(filtered, store.getZones());
    }

    private void renderAlerts() {
        List<FloodStore.FloodAlert> alerts = store.getAlerts();
        alertsEmptyView.setVisibility(alerts.isEmpty() ? View.VISIBLE : View.GONE);
        if (alertsList.getAdapter() == null) {
            alertsList.setLayoutManager(new LinearLayoutManager(this));
            alertsList.setAdapter(new FloodAlertsAdapter(alert -> {
                Intent intent = new Intent(this, FloodZoneDetailActivity.class);
                intent.putExtra(FloodZoneDetailActivity.EXTRA_ZONE_ID, alert.zoneId);
                startActivity(intent);
            }));
        }
        ((FloodAlertsAdapter) alertsList.getAdapter()).submit(alerts);
    }

    private void confirmReport(FloodObservation observation) {
        String uid = com.aquatriage.General_Module.auth.FirebaseSession.currentUid();
        if (store.confirmObservationByNearbyUser(observation.id, uid)) {
            android.widget.Toast.makeText(this,
                    R.string.m5_toast_confirmed_success,
                    android.widget.Toast.LENGTH_SHORT).show();
            render();
        }
    }

    /** Confirms, then hard-deletes the pending tag (admins lose all access). */
    private void confirmWithdraw(FloodObservation observation) {
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.m5_withdraw_title)
                .setMessage(R.string.m5_withdraw_message)
                .setNegativeButton(R.string.m5_withdraw_cancel, null)
                .setPositiveButton(R.string.m5_withdraw_confirm, (dialog, which) -> {
                    if (store.removeObservation(observation.id)) {
                        render();
                        android.widget.Toast.makeText(this,
                                R.string.m5_withdraw_done, android.widget.Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }
}
